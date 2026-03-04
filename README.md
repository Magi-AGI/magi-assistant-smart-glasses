# Magi Assistant Smart Glasses - Hardware Test App

This repository contains the Android multi-module project for the Magi Assistant Smart Glasses hardware validation.

## Repository Structure

- `:core` - Shared logic: telemetry, WebSocket client, thermal monitoring, and foreground service.
- `:test-app` - The hardware validation app implementing tests T1-T6.
- `:glasses` - Placeholder for the XR HUD application.
- `:phone` - Placeholder for the phone companion app.

## Hardware Test App (T1-T6)

The `test-app` is designed to run on the VITURE Pro Neckband to validate the hardware and environment before full MVP development. It follows the [Hardware Test Contract](https://wiki.magi-agi.org/Tools+Magi_Assistant_Smart_Glasses+Hardware_Test_Contract).

### Build Instructions

**Requirements:**
- JDK 17+ (JDK 21 from Android Studio JBR works)
- Android SDK 35
- VITURE Pro Neckband (Android)

**Command Line Build:**
```bash
./gradlew :test-app:assembleDebug
```
The APK will be generated at `test-app/build/outputs/apk/debug/test-app-debug.apk`.

### Connect to VITURE Pro Neckband

The neckband uses **Wireless ADB** (no USB ADB support).

1. On neckband: **Settings → About Neckband → tap "Build number" 7 times**
2. **Settings → System → Developer options → enable "Wireless debugging"** → Allow
3. **Wireless debugging → "Pair device with pairing code"** — note the code and IP:port

```bash
adb pair <ip>:<pairing-port>       # enter pairing code when prompted (one-time)
adb connect <ip>:<connect-port>    # different port than pairing — shown on Wireless debugging screen
adb devices -l                     # verify connection
```

Once connected, the neckband also appears in Android Studio's Running Devices list.

### Deploy and Run

1. **Echo Server (for T5/T6):**
   Run on your PC (or any machine reachable via Tailscale):
   ```bash
   cd tools/echo-server
   npm install
   npm start   # → ws://0.0.0.0:9090
   ```

2. **Install and launch:**
   ```bash
   adb install test-app/build/outputs/apk/debug/test-app-debug.apk
   adb shell am start -n com.magi.testapp/.MainActivity
   ```

3. **Pull telemetry after testing:**
   ```bash
   adb pull /sdcard/Android/data/com.magi.testapp/files/magi-test/ ./test-results/
   ```

## Next Steps

1. **Common & Coordinator Repos:** Create `magi-assistant-common` and `magi-assistant-coordinator` as separate TypeScript repositories.
2. **STT Extraction:** Extract the STT pipeline from `magi-assistant-discord` into `magi-assistant-common`.
3. **Phase 0.5 MVP:** Once the hardware tests (T1-T6) are recorded with PASS/FAIL, begin the "ReadOnly" MVP implementation using the results.
