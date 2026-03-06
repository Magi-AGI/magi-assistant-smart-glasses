# Magi Assistant Smart Glasses

## Project

Android multi-module Gradle project for VITURE Pro Neckband smart glasses.
The `:test-app` module is the hardware validation app (tests T1-T6).
The frozen test contract lives at wiki card ID 11279:
`Tools+Magi Assistant Smart Glasses+Hardware Test Contract`

## Modules

| Module | Type | Purpose |
|--------|------|---------|
| `:core` | Android library | Telemetry, WebSocket, foreground service, thermal monitor |
| `:test-app` | Android app | Hardware test UI (T1-T6) with Jetpack Compose |
| `:glasses` | Android library | Placeholder — future XR HUD |
| `:phone` | Android library | Placeholder — future phone companion |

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

# Build
./gradlew :test-app:assembleDebug

# APK output
# test-app/build/outputs/apk/debug/test-app-debug.apk
```

PowerShell equivalent:
```powershell
$env:JAVA_HOME='E:\Program Files\Android\Android Studio\jbr'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
./gradlew :test-app:assembleDebug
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
