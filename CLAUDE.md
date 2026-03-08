# Magi Assistant Smart Glasses

## Project

Android multi-module Gradle project for VITURE Pro Neckband smart glasses.
The `:test-app` module is the hardware validation app (tests T1-T6).
The frozen test contract lives at wiki card ID 11279:
`Tools+Magi Assistant Smart Glasses+Hardware Test Contract`

## Modules

| Module | Type | Purpose |
|--------|------|---------|
| `:core` | Android library | Shared protocol, coordinator client, WebSocket, foreground service, telemetry |
| `:test-app` | Android app | Hardware test UI (T1-T6) with Jetpack Compose |
| `:glasses` | Android app | XR HUD terminal viewer with voice input (Phase 0.5 + Phase 1) |
| `:phone` | Android app | Phone companion — session dashboard + emergency keyboard (Phase 2) |

## Toolchain

- **AGP** 8.13.2, **Kotlin** 2.1.10, **Gradle** 8.13, **Compose BOM** 2025.01.01
- **OkHttp** 4.12.0, **Min SDK** 28, **Compile/Target SDK** 35
- **JDK**: Android Studio bundled JBR (JDK 21) at `E:\Program Files\Android\Android Studio\jbr`
- **Android SDK**: `C:\Users\Lake\AppData\Local\Android\Sdk` (set in `local.properties`)

## Build

```bash
# Set JDK (required — system Java is JRE 8)
export JAVA_HOME="/e/Program Files/Android/Android Studio/jbr"
export PATH="$JAVA_HOME/bin:$PATH"

# Build individual modules
./gradlew :test-app:assembleDebug
./gradlew :glasses:assembleDebug
./gradlew :phone:assembleDebug

# Build all
./gradlew assembleDebug

# APK outputs
# test-app/build/outputs/apk/debug/test-app-debug.apk
# glasses/build/outputs/apk/debug/glasses-debug.apk
# phone/build/outputs/apk/debug/phone-debug.apk
```

PowerShell equivalent:
```powershell
$env:JAVA_HOME='E:\Program Files\Android\Android Studio\jbr'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
./gradlew assembleDebug
```

## Connect to VITURE Pro Neckband (Wireless ADB)

The neckband has no USB ADB — use **Wireless Debugging** over Wi-Fi.
ADB binary is at: `C:\Users\Lake\AppData\Local\Android\Sdk\platform-tools\adb.exe`

### One-time setup

1. On the neckband: **Settings → About Neckband → tap "Build number" 7 times** to unlock Developer Options
2. **Settings → System → Developer options → enable "Wireless debugging"** → tap Allow
   - If in SpaceWalker mode, the Allow prompt may not be clickable via hand tracking.
     Use the VITURE Neckband Remote phone app, or switch to Android Mode
     (press bottom-left physical button → quick settings → rightmost option)
3. In **Developer options → Wireless debugging → "Pair device with pairing code"**
   — note the pairing code and IP:port shown on screen

### Pair and connect (PowerShell)

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"

# Pair (one-time) — use the IP:port and code shown on neckband
& $adb pair <ip>:<pairing-port>    # enter pairing code when prompted

# Connect (each session) — use the IP:port from the Wireless debugging screen
# (this is a DIFFERENT port than the pairing port)
& $adb connect <ip>:<connect-port>

# Verify
& $adb devices -l
```

### Deploy

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"

# Install
& $adb install test-app/build/outputs/apk/debug/test-app-debug.apk

# Launch
& $adb shell am start -n com.magi.testapp/.MainActivity

# Pull telemetry logs after testing
& $adb pull /sdcard/Android/data/com.magi.testapp/files/magi-test/ ./test-results/
```

### Android Studio

To see the neckband in Android Studio's device list: pair + connect via wireless ADB
first (as above), then it will appear under **Running Devices**.

## Echo Server (for T5/T6)

```bash
cd tools/echo-server
npm install
npm start    # Listens on ws://0.0.0.0:9090
```

In the app, enter the server's Tailscale IP: `ws://<tailscale-ip>:9090`

## Conventions

- **No serialization libraries** — manual JSON via `TelemetrySerializer` (StringBuilder)
- **NDJSON telemetry** — one JSON line per event, written via coroutine Channel to app-specific external storage
- **Dark theme only** — pure black background for OLED XR display
- **Monospace font** — default UI font for test readability
- **App-specific storage** — `getExternalFilesDir(null)/magi-test/`, no MANAGE_EXTERNAL_STORAGE needed
- **Runtime permissions** — RECORD_AUDIO and POST_NOTIFICATIONS requested on launch

## Key Architecture Decisions

- `TelemetryLogger` takes a `Context` param (for storage path), initialized in `MagiTestApplication.onCreate()`
- `TestForegroundService` exposes live state via companion `StateFlow`s — UI collects, never creates its own WakeLock
- `ThermalMonitor.getThermalStatus()` guards `PowerManager.currentThermalStatus` with API 29 check (minSdk is 28)
- `MagiWebSocketClient` auto-reconnects on failure with 2s delay
- T4 auto-stop at 45 min cancels both load and sampling jobs

## Role System (Phase 2)

The coordinator enforces operator/viewer roles so only one device can write at a time.

### Rules
- First authenticated client → operator automatically
- `role.claim` with `force: true` → always succeeds
- Phone can claim from glasses without force (phone priority — safety net use case)
- Glasses cannot claim from phone without force
- Operator disconnects → grace period (default 5s, env `MAGI_GRACE_DISCONNECT_MS`) before auto-promoting (phone preferred)
- `roleVersion` increments on every role change to prevent stale events after reconnect races

### What viewers can do
- List/switch sessions, receive screen updates, see transcripts

### What viewers cannot do
- `session.input`, `session.signal`, `session.raw`, `audio.stream.start`, `audio.chunk`, `input.confirm`

### Protocol additions (Phase 2)
- **Client→Server:** `role.claim { force }`, `session.raw { sessionId, data }`
- **Server→Client:** `role.granted { role, roleVersion }`, `role.revoked { newRole, reason, roleVersion }`, `client.joined { clientId, deviceType, role }`, `client.left { clientId }`
- **Modified:** `client.hello` adds `deviceType`, `hello.ok` adds `role`/`clients`/`roleVersion`

### Protocol additions (Phase 3)
- **Server→Client:** `session.exited { sessionId, exitCode }` — broadcast to ALL clients when a session's PTY exits

## Shared Protocol (`:core` module)

Protocol types, parser, and serializer live in `:core` so both `:glasses` and `:phone` share them:
- `core/.../protocol/ProtocolMessage.kt` — all message data classes
- `core/.../protocol/ProtocolParser.kt` — JSON → data class (backward-compat: missing `role` defaults to `"operator"`)
- `core/.../protocol/ProtocolSerializer.kt` — data class → JSON string
- `core/.../coordinator/CoordinatorClient.kt` — WebSocket wrapper with `connect(url, token, device)`, `claimOperator(force)`, `sendRaw(sessionId, data)`
- `core/.../coordinator/CoordinatorState.kt` — connection state sealed class

## Phone App (`:phone` module)

Safety net companion app for emergency keyboard access when the AI agent fails.

### Key files
- `PhoneActivity.kt` — state-driven navigation: Settings → Dashboard → Terminal
- `PhoneStateManager.kt` — session/role state, `sendInput()`, `sendRaw()`, `claimOperator()`
- `ui/settings/PhoneSettingsScreen.kt` — coordinator URL + token fields
- `ui/dashboard/SessionDashboard.kt` — scrollable session list
- `ui/dashboard/ConnectionStatusBar.kt` — connection state + role badge
- `ui/terminal/PhoneTerminalScreen.kt` — full terminal with auto-scroll
- `ui/terminal/SpecialKeyBar.kt` — Ctrl+C/D/Z, Tab, Esc, arrow keys (sends `session.raw`)
- `ui/terminal/KeyboardInputBar.kt` — text input (operator) or "Take Control" button (viewer)
- `ui/terminal/RoleClaimDialog.kt` — confirmation dialog for claiming operator

## Phase 3: Operational Hardening

### Exponential Backoff (Android `:core`)
- `MagiWebSocketClient.scheduleReconnect()`: base 1s, 2x factor, max 30s, ±500ms jitter
- `reconnectAttempt` resets on successful protocol handshake (`hello.ok`), NOT on socket open — prevents battery-draining rapid retry loops when TCP connects but auth fails
- `resetBackoff()` called by `CoordinatorClient` after receiving `HelloOk`
- `CoordinatorState.Reconnecting(attempt: Int)` — data class with attempt count (was `data object`)
- UI shows attempt number in glasses TopBar and phone ConnectionStatusBar

### Graceful Disconnect Window (Coordinator)
- `RoleManager(graceMs)` — waits before auto-promoting after operator disconnect (default 5s, env `MAGI_GRACE_DISCONNECT_MS`)
- During grace: new client gets operator via normal `addClient()` flow (no ID matching needed)
- `claimOperator()` during grace cancels the timer
- `graceMs=0` preserves instant behavior for tests
- `onAutoPromote` callback sends `role.granted` to deferred promoted client

### Orphaned Session Timeout (Coordinator)
- `SessionManager` tracks authenticated clients via `Set<string>` keyed by real client IDs (not integer counter — avoids drift)
- When all clients disconnect: idle timer starts per running session (default 5 min, env `MAGI_IDLE_TIMEOUT_MS`)
- On timeout: SIGINT → wait 10s → SIGKILL if still running
- Client reconnects: all idle/kill timers cancelled
- Session exits naturally: clears its own timers

### Emergency Signals During Grace Period
- `session.signal` (SIGINT/SIGKILL) allowed from any authenticated client when no operator is present (e.g., during grace window)
- Uses `requireOperatorOrNoOperator()` check — prevents "uncontrollable system" during brief disconnects
- All other write operations (input, raw, audio) still require operator

### PTY Grid Consensus (Coordinator)
- Only operator's `client.grid` drives `resizeAll()` on PTY
- Viewer `client.grid` stored on `ClientConnection` but ignored for resize
- Role change (claim/auto-promote) triggers `resizeToOperator()`
- `SessionManager.resizeAll(cols, rows)` resizes all running sessions

### Session Lifecycle Events
- `Session.onExit` callback: fires on PTY exit with `(sessionId, exitCode)`
- `SessionManager.onSessionExit` callback: forwarded to WebSocketServer
- `session.exited` broadcast to ALL authenticated clients (not just viewers of that session)
- Android: `ProtocolMessage.SessionExited(sessionId, exitCode)` + parser support

## Known Phase 1 Limitations

- No pre-ready audio prebuffer (first ~200ms of speech may be lost before AudioStreamReady)
- Coordinator test suite: 40 tests (12 RoleManager unit + 14 WebSocketServer integration + 8 GraceDisconnect unit + 6 GridConsensus integration)
- `vitest.config.ts` excludes `dist/` to prevent duplicate test execution

## Test Screens

| Test | Screen | What it does |
|------|--------|-------------|
| T1 | Button Keycodes | `dispatchKeyEvent` → SharedFlow → live log + counters |
| T2 | Touchpad Gestures | Hover-based gesture classifier + raw MotionEvent capture |
| T3 | Font Legibility | 18 conditions (6 sizes x 3 colors), PASS/FAIL per condition |
| T4 | Thermal Endurance | 45 min load (audio + rendering), 30s sampling, temp curve |
| T5 | Network/Routing | WebSocket ping RTT, packet loss, Tailscale detection, reconnect test |
| T6 | FG Service | WakeLock + heartbeat + screen state, service-backed live dashboard |

## Hardware Test Results (2026-03-06)

**All tests PASS. GO for ReadOnly MVP (Phase 0.5).**
Full results: wiki card ID 11285 (`Tools+Magi Assistant Smart Glasses+Hardware Test Results`)

## VITURE-Specific Hardware Notes

- **Touchpad uses HOVER events**: Swipes arrive as `ACTION_HOVER_ENTER/MOVE` pairs (pressure 0.0), NOT `DOWN/MOVE/UP`. Standard `GestureDetector.onFling()` does not fire for swipes. Use `GestureClassifier` with 150ms time-gap segmentation.
- **Auto-shutdown**: Firmware powers off after ~5 min screen-off. Must disable in device settings for background operation.
- **Wireless ADB only**: No USB debug port. Pair via Settings → Developer Options → Wireless Debugging.
- **Tailscale uses `tun0`**: Not `tailscale0`. Check for 100.x.x.x addresses on `tun0` interface.
- **Cleartext WebSocket**: Requires `network_security_config.xml` with `cleartextTrafficPermitted="true"` for `ws://`.
