# GyroMouse — Gyroscope Virtual Mouse

**English** | [简体中文](docs/README.zh-CN.md) | [繁體中文](docs/README.zh-TW.md) | [日本語](docs/README.ja.md) | [한국어](docs/README.ko.md) | [Deutsch](docs/README.de.md) | [Français](docs/README.fr.md) | [Español](docs/README.es.md) | [Italiano](docs/README.it.md) | [Português](docs/README.pt.md) | [Русский](docs/README.ru.md)

**Bring a phone with a broken touch screen back to life.**

GyroMouse is an accessibility app that lets you fully operate an Android phone without ever touching the screen: **tilt the phone** to move an on-screen pointer, use the **volume keys** to tap and drag, and **flick the phone** to trigger Back and Home. It works on any Android 8.0+ device whose touch screen is broken but whose display still works, as long as the initial setup can be done with an external mouse or ADB.

## Features

| Action | Gesture |
|--------|---------|
| Move the pointer | Tilt the phone (the pointer rolls toward the lowered side; steeper = faster) |
| Tap | Volume up, short press |
| Long-press | Volume up, long press (≥ 0.45 s) |
| Drag / swipe | **Hold volume down + tilt** (release = finger up) |
| Re-center | Volume down, short press (current grip becomes neutral; pointer returns to screen center) |
| Back | Flick the phone left |
| Home | Flick the phone down |

Additional highlights:

- **Device-independent**: pointer size and speed are density-scaled (dp), so the feel is consistent on any resolution; landscape and portrait are both supported
- **In-app settings**: pointer sensitivity (30–300 %), flick gestures on/off, flick trigger force (50–200 %) — applied instantly
- **Multi-language**: 17 languages, falling back to English
- **Aggressive keep-alive**: persistent foreground notification + wake lock + a watchdog that re-enables the accessibility service if the system kills it + boot autostart
- **Direct Boot aware**: after a reboot the pointer works **before the first unlock**, so you can enter your lock-screen PIN — essential when the touch screen is dead
- **Zero dependencies**: pure Java, no third-party libraries, tiny APK

## How it works

- **Pointer overlay**: an accessibility `TYPE_ACCESSIBILITY_OVERLAY` window that never intercepts touch events
- **Pose sensing**: `TYPE_GAME_ROTATION_VECTOR` (gyroscope + accelerometer fusion, no magnetometer drift; falls back to `TYPE_ROTATION_VECTOR`); tilt relative to a calibrated neutral pose maps to pointer velocity through a dead zone and gain curve
- **Input injection**: `AccessibilityService.dispatchGesture()` for taps, long-presses, and continuous drags (`StrokeDescription.continueStroke`) — no root required
- **Volume-key capture**: accessibility key-event filtering (`FLAG_REQUEST_FILTER_KEY_EVENTS`)
- **Flick detection**: a permanent gyroscope listener watches angular velocity; a positive Z-axis peak = left flick (Back), a negative X-axis peak = down flick (Home). Default thresholds were derived from recorded real-gesture data and sit well above normal-use levels; after a flick the pointer freezes for 0.7 s and a 0.9 s refractory period prevents double triggers

## Requirements

- Android 8.0 (API 26) or newer
- A rotation vector sensor (virtually all phones; flick gestures additionally need a gyroscope)
- **One** of the following for initial setup:
  - A USB-C / OTG mouse (simplest — plug-and-play, natively supported by Android)
  - A computer with ADB (USB debugging must have been enabled before the screen broke)

## Installation

### Option A: external mouse (no computer needed)

1. Install the APK with the mouse (build it yourself or download from Releases)
2. Open GyroMouse, tap "Open Accessibility settings", and enable the **GyroMouse pointer** service
3. Once the pointer appears, unplug the mouse — tilt + volume keys take over

### Option B: ADB (no extra hardware needed)

```bash
# Install
adb install app-debug.apk

# Enable the accessibility service without touching the screen
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### Strongly recommended: ADB hardening (keep-alive and self-revival)

These one-time commands let the watchdog re-enable the service after the system kills it, and exempt the app from battery-saver kills. They survive app updates:

```bash
# Allow the app to rewrite the accessibility setting (key to self-revival)
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# Show the persistent notification
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# Battery-optimization whitelist + background-run exemptions
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### Heavily customized Android systems

Some manufacturers ship aggressive app-launch managers that kill background services regardless of the settings above. If your system has an "app launch management" / "autostart" screen, switch GyroMouse to **manual management** and allow auto-launch, secondary launch, and background activity.

## Tips

- After changing how you hold the phone, short-press volume down to re-center on the new grip
- Flick gestures firing accidentally (or not at all)? Adjust "flick trigger force" in the app, or turn flicks off
- Text input: click the on-screen keyboard with the pointer; voice typing works well for longer text
- For desk use, [scrcpy](https://github.com/Genymobile/scrcpy) mirrors and controls the phone from a computer; GyroMouse covers you away from the desk

## Building from source

A standard Android Gradle project — open it in Android Studio, or:

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

No third-party dependencies; `compileSdk 36 / minSdk 26 / targetSdk 34`.

## Tuning flick gestures (advanced)

Flick thresholds vary from person to person. The service can record raw sensor data for offline analysis:

```bash
# Start recording (gyroscope + linear acceleration, ~400 Hz, CSV)
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ... perform your gesture a number of times ...
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# Retrieve the data (format: timestamp_ns,type(G/A),x,y,z)
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

Find the dominant axis and peak magnitude of each flick, then adjust `FLICK_BACK_Z` / `FLICK_HOME_X` in `GyroMouseService.java`. Dragging and flick detection are suspended while recording.

## Known limitations

- The initial accessibility authorization cannot be fully bypassed — that is Android's security design; a phone with neither USB debugging nor an OTG mouse cannot complete setup
- Volume-key events injected via ADB (`input keyevent`) bypass the accessibility key filter — testing the volume keys requires pressing the physical buttons
- The permanent wake lock prioritizes "never gets killed" over battery life; the target device usually stays plugged in
- The pointer works on the lock-screen PIN pad (Direct Boot), but some vendor lock screens may restrict injected gestures

## License

[MIT License](LICENSE)
