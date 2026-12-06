# Quickstart: FbRadioProbe

Validation and run guide. Field semantics: [contracts/data-dictionary.md](contracts/data-dictionary.md).
Export format: [contracts/csv-schema.md](contracts/csv-schema.md).

## Prerequisites

- PC: Git; Android Studio 2026.2.2 (bundles AGP 9.5.3 and the JDK used for builds:
  `C:\Program Files\Android\Android Studio\jbr`, OpenJDK 25; app code targets Java 17);
  Android SDK at `%LOCALAPPDATA%\Android\Sdk` with platform android-37, build-tools 36.0.0 and
  platform-tools (adb). `local.properties` (git-ignored) holds `sdk.dir`. Gradle 9.8.1 via the
  wrapper. From a terminal set `JAVA_HOME` to the Studio JBR before running `gradlew`.
- Phone: physical, non-rooted Android 12+ with SIM and mobile data, Developer options + USB
  debugging on, official Facebook (and optionally Facebook Lite) logged in to a test account.

## Build and test (Windows: `gradlew.bat`)

```bash
./gradlew clean testDebugUnitTest      # JUnit: conversion, CA rules, rows, CSV, report
./gradlew assembleDebug
adb devices                            # phone must show as "device"
./gradlew installDebug
./gradlew connectedDebugAndroidTest    # instrumented tests on the phone
```

Expected: all unit tests pass; `assembleDebug` produces `app/build/outputs/apk/debug/app-debug.apk`;
`lint` reports no `NewApi` errors.

## Grant access on the phone (normal path, no adb)

1. Open FbRadioProbe → follow the consent screens: Location (choose **Precise**), Phone,
   Notifications.
2. Usage access: the app opens Settings → Special app access → Usage access → enable FbRadioProbe.
3. VPN (for the rate estimate): accept the system VPN dialog when asked.
4. Optional: Settings → Accessibility → FbRadioProbe Reels detector (on Android 13+ a side-loaded
   app may first need App info → ⋮ → Allow restricted settings).

Developer-only shortcuts for a debug build: see guide §8 (`adb shell pm grant …`,
`adb shell appops set com.example.fbradioprobe GET_USAGE_STATS allow`).

## Run a validation session

1. Tap **Start**; confirm the "Recording" notification.
2. Switch to Facebook → Reels; watch for 10 minutes; return; tap **Stop**.
3. Open the live screen during the run: all 44 fields listed; NULL fields show a reason;
   NOT COLLECTABLE fields say "Not collectable on a non-rooted phone".
4. Tap **Export**, choose Downloads; then on the PC:

```bash
adb pull /sdcard/Download/fbradioprobe_<session_id>.csv .
adb pull /sdcard/Download/fbradioprobe_<session_id>_availability.md .
adb shell dumpsys telephony.registry > dumpsys.txt   # cross-check radio/CA values
```

## Expected outcomes

| Check | Expected |
|---|---|
| Row count | ≥ 570 rows for 10 min at 1 s (SC-001) |
| Header | 50 columns, dictionary order |
| NOT COLLECTABLE columns 5,6,8,9,10,11,13 | empty in every row; `null_reasons` = NOT_COLLECTABLE_NON_ROOT |
| Every empty dictionary cell | has a reason in `null_reasons` |
| `ca_flag` | TRUE only with ≥ 2 values in `cell_bandwidths`; no "active" anywhere |
| Background rows | `bitrate_source` = none, empty estimate |
| Report | 44 lines; percentages equal a recount of the CSV |
| `sync_state` after export | EXPORTED |
