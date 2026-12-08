# Implementation Plan: FbRadioProbe – Facebook Radio & Playback Telemetry

**Branch**: `001-fb-radio-telemetry` | **Date**: 2026-12-06 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-fb-radio-telemetry/spec.md`

## Summary

A Java Android app (minSdk 31) that, during a user-started session, samples every 1 s (plus
event-triggered rows) the location, LTE/NR radio values, reported carrier-aggregation state,
Facebook foreground state, battery and device data, and an estimate of Facebook's downlink data
rate, and stores one 44-field row per sample in a local Room database. Values the phone does not
report become NULL with a reason code; the 7 player-internal fields are always NULL with
`NOT_COLLECTABLE_NON_ROOT`. Sessions export as CSV plus a data-availability report through the
Storage Access Framework. Risky behaviour (per-device availability, CA stickiness, background
cell-info flow, VPN forwarding, accessibility, latencies) is resolved by spikes S1–S7 on a real
phone before the dependent tasks run.

## Technical Context

**Language/Version**: Java, language level 17 (source/target compatibility 17); no Kotlin in app
source. Build JDK: 17 or 21 (machine has JDK 21 at `%USERPROFILE%\.jdks\ms-21.0.7`).

**Primary Dependencies**: AndroidX AppCompat, Material Components, ConstraintLayout, ViewBinding;
Room (runtime + `annotationProcessor` compiler); Google Play services Location
(`FusedLocationProviderClient`). Exact versions are pinned in `gradle/libs.versions.toml` and
verified against the installed SDK/Gradle in implement phase 8a.

**Storage**: Room over SQLite: `SessionEntity` and `MeasurementRow` (44 dictionary columns + 6
supporting columns, see [data-model.md](data-model.md)). CSV/report export via
`ACTION_CREATE_DOCUMENT` (SAF).

**Testing**: JUnit 4 local unit tests (`testDebugUnitTest`) for all pure-Java logic (conversion,
sentinel mapping, CA rules, rate estimator, row assembly, CSV, report). Instrumented tests
(`connectedDebugAndroidTest`) on a physical phone for radio, location, usage-stats and VPN paths.

**Target Platform**: Android 12+ (API 31+), physical non-rooted phones with a SIM. compileSdk and
targetSdk = latest stable installed (provisionally 36; confirmed in 8a).

**Project Type**: mobile-app (single Gradle module `app`).

**Performance Goals**: ≥ 95 % of expected rows (SC-001); sampling work per tick < 50 ms on the
sampler thread; Room writes batched (every 10 rows or 10 s).

**Constraints**: non-root, public SDK only, no privileged permissions (constitution I, V); no
payload storage (VI); no visible Facebook playback degradation (VII); data stays on device.

**Scale/Scope**: sessions of minutes to a few hours; ≈ 3 600 rows/hour/session; one tester per
phone; ~6 screens (consent flow, main, live, settings, export, debug spikes).

## Source Decisions (public SDK only)

All APIs below exist at or below API 30, so they are available at minSdk 31; lint `NewApi` is
kept as an error to catch mistakes. Permission notes were checked on developer.android.com
(see [research.md](research.md) §1).

| Area | API | Permission / access |
|---|---|---|
| Time | `System.currentTimeMillis()`, `SystemClock.elapsedRealtimeNanos()` | none |
| Location | `FusedLocationProviderClient`, fallback `LocationManager` | `ACCESS_FINE_LOCATION` (+ COARSE) |
| Operator / network type | `TelephonyManager.createForSubscriptionId(defaultDataSubId)`, `getNetworkOperatorName()`, `getNetworkOperator()`, `getDataNetworkType()` | `READ_PHONE_STATE` |
| 5G NSA / display | `TelephonyCallback.DisplayInfoListener` → `TelephonyDisplayInfo.getOverrideNetworkType()` | `READ_PHONE_STATE` |
| Signal | `CellSignalStrengthLte` (`getRsrp/getRsrq/getRssnr/getCqi/getRssi/getTimingAdvance/getLevel`) and `CellSignalStrengthNr` (`getSsRsrp/getSsRsrq/getSsSinr`) **of the registered cell in the latest `requestCellInfoUpdate()` / `CellInfoListener` result**. `SignalStrength` (`getSignalStrength()` / `SignalStrengthsListener`) is not a value source: S1 found it up to 59 s stale and disagreeing with CellInfo. `signal_level` likewise comes from the registered cell's `getLevel()` (data-dictionary row 23 still names `SignalStrength.getLevel()` first and needs the same change) | `READ_PHONE_STATE` + `ACCESS_FINE_LOCATION` (CellInfo) |
| Cell identity | `TelephonyCallback.CellInfoListener`, `requestCellInfoUpdate()`, `CellIdentityLte` (`getCi/getPci/getEarfcn/getBands/getBandwidth`), `CellIdentityNr` (`getNci/getPci/getNrarfcn/getBands`) | `READ_PHONE_STATE` + `ACCESS_FINE_LOCATION` |
| Bandwidths / CA | `TelephonyCallback.ServiceStateListener` → `ServiceState.getCellBandwidths()` | `READ_PHONE_STATE` + location (fine for full info) |
| Transport | `ConnectivityManager.NetworkCallback` + `NetworkCapabilities.hasTransport()` | `ACCESS_NETWORK_STATE` (normal) |
| Foreground app | `UsageStatsManager.queryEvents()` (`ACTIVITY_RESUMED`/`ACTIVITY_PAUSED`/`ACTIVITY_STOPPED`) for `com.facebook.katana`, `com.facebook.lite`, polled every 500 ms (S6: detected in about 0.3 s, worst 0.6 s, 1.7 s on a cold start); `<queries>` declaration. Rule (S6): Facebook is in front while the Facebook activity (class) that resumed last has not paused or stopped; PAUSED/STOPPED of an older Facebook activity is ignored (it can arrive after the new screen's RESUMED); any other package's RESUMED means Facebook left | Usage access (`PACKAGE_USAGE_STATS`, user-granted special access) |
| Battery / device | `BatteryManager.BATTERY_PROPERTY_CAPACITY`, `Build` | none |
| Rate tier2 | `VpnService` with `Builder.addAllowedApplication()` for installed Facebook package(s); per-flow downlink byte counts; TLS ClientHello SNI and DNS answers → host names | VPN consent (`VpnService.prepare`), `BIND_VPN_SERVICE` on the service |
| Rate tier3 | `TrafficStats.getTotalRxBytes()` / `getMobileRxBytes()` deltas while Facebook is foreground (`getUidRxBytes` returns UNSUPPORTED for other UIDs) | none |
| Watch time (optional) | `AccessibilityService` restricted to Facebook packages, reads only window class/ids to detect a Reels screen; stores no on-screen text | user enables in Settings |

### Permissions and special access (complete list)

| Item | Kind | Justification (fields) | Granted by |
|---|---|---|---|
| `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION` | runtime | lat/lon; cell identity (cell_id, pci, band, frequency, nr_pci, nr_frequency) | consent screen → system dialog (Precise) |
| `READ_PHONE_STATE` | runtime | network_type, display info, service state, cell info | consent screen → system dialog |
| `POST_NOTIFICATIONS` | runtime (API 33+) | foreground-service notification | consent screen → system dialog |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION` | normal (manifest) | keep sampling while Facebook is in front | install |
| `ACCESS_NETWORK_STATE` | normal (manifest) | transport | install |
| `PACKAGE_USAGE_STATS` (Usage access) | user-granted special access (app-op) | app_foreground, watch_duration_s, segment_start_timestamp | Settings → Usage access |
| VPN consent (`VpnService.prepare`), service with `BIND_VPN_SERVICE` | user consent | estimated_bitrate_kbps tier2, cdn_host | system VPN dialog |
| Accessibility service (optional) | user-enabled service | watch_duration_basis = REELS_SCREEN_VISIBLE | Settings → Accessibility |
| `<queries>` for `com.facebook.katana`, `com.facebook.lite` | manifest | package visibility for foreground detection and VPN allow-list | install |
| `ACCESS_BACKGROUND_LOCATION` | runtime, separate settings step | **only if spike S3 proves it necessary**; otherwise absent | — |

Nothing in this list is privileged, signature-level, or obtainable only via ADB. Forbidden and
checked absent from the merged manifest: `READ_PRECISE_PHONE_STATE`,
`READ_PRIVILEGED_PHONE_STATE`, `MODIFY_PHONE_STATE`, any signature/privileged permission.

### Video-host matching (for `bitrate_confidence` = high)

A flow counts as "video host matched" when its SNI/DNS host name matches an entry of a
configurable host-pattern list (`res/raw/video_host_patterns.txt`). The list is **empty until
spike S4** records the host names actually seen carrying Facebook video on the test phones; no
pattern is assumed in advance. While the list is empty, confidence is never high.

**Never used**: `PhysicalChannelConfigListener` (needs `READ_PRECISE_PHONE_STATE`), hidden APIs,
reflection into framework classes, `ServiceState.toString()` parsing, `isUsingCarrierAggregation()`.

### Runtime architecture

- `MainActivity` (visible) starts `CollectionService`, a foreground service with
  `foregroundServiceType="location"` (manifest declares `FOREGROUND_SERVICE` and
  `FOREGROUND_SERVICE_LOCATION`). A location FGS cannot be started from the background, so start is
  only from the visible activity.
- Telephony callbacks and the connectivity callback update a thread-safe `RadioSnapshot` /
  `NetworkSnapshot`; a single-threaded `ScheduledExecutorService` ticks every interval (default
  1 s), plus an immediate tick on cell change, network-type change, or Facebook foreground change.
- On each tick `RowAssembler` (pure Java) turns the latest snapshots into a `MeasurementRow`, using
  `SentinelMapper` (sentinel → NULL + reason), `ChannelConverter` (EARFCN/NRARFCN → MHz/band),
  `CaClassifier`, `RateEstimator`, `WatchTimeTracker`; rows are written in batches to Room.
- Session auto-end: `ForegroundDetector` tracks time since Facebook last left the foreground;
  ≥ 30 min → session ends. Its foreground rule is the per-activity rule in Source Decisions
  (S6).
- Radio values refresh about every 2 s on the test phone (S7), so at the default 1 s interval a
  value usually repeats in 2 consecutive rows; location fixes arrive about every 2 s (S3), so a row's
  lat/lon is the latest fix and is typically 1 to 3 s older than the row's timestamp (up to about
  10 s seen; the dictionary has no separate fix-time column).
- Optional `ProbeVpnService` forwards all Facebook packets (TCP, UDP, DNS, QUIC) and exposes
  per-flow downlink counters and host names to `RateEstimator`; build-vs-reuse decided by S4.

### Rules implemented exactly from the spec

- **CA** (FR-011–013): `getCellBandwidths()` length ≥ 2 → `ca_flag`=TRUE,
  `ca_source`=SERVICE_STATE_BANDWIDTHS; length 1 → FALSE, SERVICE_STATE_BANDWIDTHS; empty / no
  ServiceState → NULL, `ca_source`=NONE, unless the display override is `LTE_CA` /
  `LTE_ADVANCED_PRO` → NULL, `ca_source`=DISPLAY_INFO_INDICATOR. Display alone never sets TRUE. All
  labels say "reported".
- **Rate** (FR-014, FR-015a–c): Facebook not foreground → none. tier2 if VPN running and flows
  seen; else tier3 if Facebook foreground; Wi-Fi caps at tier3/low. Confidence high only for tier2 +
  steady window (coefficient of variation of the last five 1 s values ≤ 0.5 — provisional
  threshold, recalibrated from S4 evidence and recorded in research.md) + foreground + video-host match. 5 s smoothing window.
- **Est. cell distance**: `timing_advance × 78.12 m` (LTE TA step = 16·Ts ≈ 78.12 m); NULL when TA
  is NULL.
- **Sentinels**: `Integer.MAX_VALUE`, `CellInfo.UNAVAILABLE`, `CellInfo.UNAVAILABLE_LONG`, channel
  `-1`/out-of-range, empty band arrays → NULL + `DEVICE_DID_NOT_REPORT` (or `PERMISSION_LIMITED`
  when only coarse location is granted, `NO_SERVICE` without service, `NOT_APPLICABLE_RAT` for
  LTE fields on an NR-only/non-LTE RAT and NR fields with no NR cell).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Check | Pre-design | Post-design |
|---|---|---|---|
| I Non-root | Only user-grantable permissions/special access; no root/ADB-only/privileged/carrier paths | PASS | PASS |
| II Truthful data | NULL + reason everywhere; sentinels → NULL; NOT COLLECTABLE constant NULL | PASS | PASS (data-model `NullReason`, `SentinelMapper`) |
| III Classes | One dictionary with class per field; estimates carry source + confidence | PASS | PASS ([contracts/data-dictionary.md](contracts/data-dictionary.md)) |
| IV CA honesty | "reported" wording; display indicator never TRUE | PASS | PASS (CA rules above; column name stays `ca_flag`, while UI label, CSV notes and report say "reported multiple serving cells") |
| V Public APIs | No hidden APIs/reflection/toString parsing; `PhysicalChannelConfigListener` excluded | PASS | PASS |
| VI Privacy | Consent screens; no content; no payloads; local only; no ads/analytics | PASS | PASS (VPN stores counters + host names only) |
| VII Overhead | Interval configurable; battery measured | PASS | PASS (S4 + validation measure overhead) |
| VIII Engineering | Java 17, AndroidX, Gradle, JUnit + instrumented | PASS | PASS |
| IX Verification | Spikes before dependent tasks; validation.md per field | PASS | PASS |

No violations; Complexity Tracking is empty.

## Project Structure

### Documentation (this feature)

```text
specs/001-fb-radio-telemetry/
├── plan.md              # This file
├── research.md          # Phase 0: API verification, decisions, spikes S1–S7
├── data-model.md        # Phase 1: Room entities, enums, null-reason codes
├── quickstart.md        # Phase 1: build, install, grant access, run, pull CSV
├── contracts/
│   ├── data-dictionary.md  # 44 fields: class, source, null rule, CSV position
│   └── csv-schema.md       # CSV + availability-report format
├── checklists/
└── tasks.md             # Phase 2 (/speckit-tasks)
```

### Source Code (repository root)

```text
app/src/main/java/com/example/fbradioprobe/
├── data/          # AppDatabase, SessionEntity, MeasurementRow, DAOs, enums, DataDictionary
├── radio/         # ChannelConverter (EARFCN/NRARFCN), SentinelMapper, CaClassifier, CellDistance
├── collect/       # RadioSnapshot, TelephonySource, LocationSource, NetworkSource,
│                  # ForegroundDetector, DeviceInfoSource, BatterySource, RowAssembler, Sampler
├── rate/          # RateEstimator, Tier3CounterSource, FlowStats
│   └── vpn/       # ProbeVpnService, packet forwarder (per S4), SniParser, DnsParser
├── watch/         # WatchTimeTracker, ReelsAccessibilityService (optional)
├── export/        # CsvWriter, AvailabilityReport, JsonMini (flat null_reasons map)
├── service/       # CollectionService (foreground, type location)
└── ui/            # MainActivity, ConsentFlow, LiveActivity, SettingsActivity, ExportActivity
app/src/debug/java/com/example/fbradioprobe/spike/   # spike tooling (debug builds only)
app/src/test/java/com/example/fbradioprobe/          # JUnit (pure Java)
app/src/androidTest/java/com/example/fbradioprobe/   # instrumented (physical phone)
```

**Structure Decision**: single Android application module `app`. Pure logic (`radio`, `export`,
`RowAssembler`, `RateEstimator`, `CaClassifier`) has no Android imports so it runs under plain
JUnit; Android-facing sources wrap platform APIs and feed snapshots into it. Spike tooling lives in
the `debug` source set so release builds never ship it.

## Complexity Tracking

No constitution violations to justify.
