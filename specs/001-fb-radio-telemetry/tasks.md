---
description: "Task list for FbRadioProbe (001-fb-radio-telemetry)"
---

# Tasks: FbRadioProbe – Facebook Radio & Playback Telemetry

**Input**: Design documents from `specs/001-fb-radio-telemetry/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: Requested (constitution VIII and guide): one JUnit task per field group, instrumented
tests wherever a physical phone is required.

**Organization**: Setup → Foundational (spike-independent, pure Java) → Research spikes
(BLOCKING every user story) → user stories in priority order → field validation on device →
polish.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: US1–US6 from spec.md; SPK = research spike; VAL = field validation
- Paths are repository-relative. Abbreviations used below:
  `MAIN` = `app/src/main/java/com/example/fbradioprobe`,
  `TEST` = `app/src/test/java/com/example/fbradioprobe`,
  `ATEST` = `app/src/androidTest/java/com/example/fbradioprobe`,
  `DBG` = `app/src/debug/java/com/example/fbradioprobe/spike`,
  `EV` = `specs/001-fb-radio-telemetry/evidence`.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Buildable Gradle project with the agreed stack.

- [X] T001 Verify/pin plugin and library versions (AGP, Gradle wrapper, AndroidX, Material, Room, Play services Location) against the installed SDK in `gradle/libs.versions.toml`, and generate the Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`)
- [X] T002 Configure `app/build.gradle`: Java 17 source/target, minSdk 31, compileSdk/targetSdk latest installed, ViewBinding, Room `annotationProcessor` with schema export to `app/schemas/`, lint `NewApi` as error, JUnit 4 + AndroidX test deps
- [X] T003 [P] Create package skeleton per plan (`MAIN/data`, `radio`, `collect`, `rate/vpn`, `watch`, `export`, `service`, `ui`) and debug source set `DBG/` with a placeholder `package-info.java` in each
- [X] T004 [P] Create `local.properties` with `sdk.dir` pointing to the installed Android SDK (git-ignored) and record the JDK used for builds in `specs/001-fb-radio-telemetry/quickstart.md` §Prerequisites
- [X] T005 Add manifest-permission guard: a JUnit test that parses `app/src/main/AndroidManifest.xml` and fails on `READ_PRECISE_PHONE_STATE`, `READ_PRIVILEGED_PHONE_STATE`, `MODIFY_PHONE_STATE` in `TEST/ManifestGuardTest.java`

---

## Phase 2: Foundational (Blocking Prerequisites, spike-independent)

**Purpose**: Data model, dictionary constants, null-reason handling and channel conversion. None of
these depend on spike results.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T006 [P] Create enums `NullReason`, `AvailabilityClass`, `BitrateSource`, `BitrateConfidence`, `CaSource`, `SyncState`, `Transport`, `WatchDurationBasis`, `EndReason` per data-model.md §Enums in `MAIN/data/enums/*.java`
- [X] T007 [P] Create `DataDictionary` (44 entries in dictionary order: column name, original name, class, display label, CSV position; plus 6 supporting columns) per contracts/data-dictionary.md in `MAIN/data/DataDictionary.java`
- [X] T008 [P] JUnit `DataDictionaryTest`: 44 fields; class counts 11/5/16/5/7; positions 1–50 contiguous; the 7 NOT_COLLECTABLE fields are exactly data-model.md `MeasurementRow.reel_number`, `.reel_duration`, `.current_quality_label`, `.buffer_health_s`, `.max_resolution`, `.reel_url`, `.playing_bitrate_kbps`; no label contains "active" for CA, in `TEST/data/DataDictionaryTest.java`
- [X] T009 Create Room entity `SessionEntity` with data-model.md `SessionEntity.session_id`, `SessionEntity.started_at`, `SessionEntity.ended_at`, `SessionEntity.end_reason`, `SessionEntity.sampling_interval_ms`, `SessionEntity.device_model`, `SessionEntity.os_version`, `SessionEntity.schema_version` in `MAIN/data/SessionEntity.java`
- [X] T010 Create Room entity `MeasurementRow` with all 44 dictionary columns (types per data-model.md `MeasurementRow.*` table, including the NOT COLLECTABLE columns data-model.md `MeasurementRow.reel_number`, `MeasurementRow.reel_duration`, `MeasurementRow.current_quality_label`, `MeasurementRow.buffer_health_s`, `MeasurementRow.max_resolution`, `MeasurementRow.reel_url`, `MeasurementRow.playing_bitrate_kbps`) and supporting columns data-model.md `MeasurementRow.transport`, `.null_reasons`, `.watch_duration_basis`, `.schema_version`, `.earfcn`, `.nrarfcn`; index (`session_id`,`timestamp`) in `MAIN/data/MeasurementRow.java`
- [X] T011 Create `SessionDao` and `MeasurementDao` (insert batch, rows by session ordered by timestamp/row_id, mark session EXPORTED, delete session, delete all, close dangling sessions) in `MAIN/data/SessionDao.java`, `MAIN/data/MeasurementDao.java`
- [X] T012 Create `AppDatabase` (version 1, exportSchema) in `MAIN/data/AppDatabase.java`
- [X] T013 [P] Implement `JsonMini` flat string→string JSON writer/reader for data-model.md `MeasurementRow.null_reasons` in `MAIN/export/JsonMini.java`
- [X] T014 [P] JUnit `JsonMiniTest` (escaping, empty map, round trip) in `TEST/export/JsonMiniTest.java`
- [X] T015 [P] Implement `NullableValue<T>` (value or NullReason) and `RowBuilder` that enforces data-model.md V1 (every NULL dictionary column gets exactly one reason) and V2: data-model.md `MeasurementRow.reel_number`, `MeasurementRow.reel_duration`, `MeasurementRow.current_quality_label`, `MeasurementRow.buffer_health_s`, `MeasurementRow.max_resolution`, `MeasurementRow.reel_url`, `MeasurementRow.playing_bitrate_kbps` are always NULL + NOT_COLLECTABLE_NON_ROOT, in `MAIN/collect/RowBuilder.java`
- [X] T016 [P] JUnit `RowBuilderTest` for V1 and V2 in `TEST/collect/RowBuilderTest.java`
- [X] T017 [P] Implement `SentinelMapper` (Integer.MAX_VALUE, CellInfo.UNAVAILABLE, UNAVAILABLE_LONG, negative/out-of-range channels, empty band arrays → NULL + reason; data-model.md V3) as pure Java taking raw ints/longs in `MAIN/radio/SentinelMapper.java`
- [X] T018 [P] JUnit `SentinelMapperTest` in `TEST/radio/SentinelMapperTest.java`
- [X] T019 [P] Implement `ChannelConverter`: EARFCN→DL MHz and band (3GPP TS 36.101 table), NRARFCN→MHz (TS 38.104 global raster) and candidate NR bands, for data-model.md `MeasurementRow.frequency`, `.nr_frequency`, `.band`, `.earfcn`, `.nrarfcn` in `MAIN/radio/ChannelConverter.java`
- [X] T020 [P] JUnit `ChannelConverterTest` with published reference points (e.g. EARFCN 1300 → band 3, 1815.0 MHz; EARFCN 6300 → band 20, 806.0 MHz; NRARFCN 620000 → 3300.00 MHz; NRARFCN 0 → 0 MHz; out-of-range → NULL) in `TEST/radio/ChannelConverterTest.java`
- [X] T021 [P] Implement `CellDistance` (TA × 78.12 m; NULL iff TA NULL, data-model.md V9) in `MAIN/radio/CellDistance.java`
- [X] T022 [P] JUnit `CellDistanceTest` in `TEST/radio/CellDistanceTest.java`

**Checkpoint**: `./gradlew testDebugUnitTest` green (implement phase 8a stops here for review).

---

## Phase 3: Research Spikes (BLOCKING all user stories)

**Purpose**: Replace assumptions with device evidence. Tooling only in the debug source set. The
agent builds tooling and instructions; the tester runs it on a physical non-rooted phone and pastes
logs. **Results are never written without pasted evidence.**

- [X] T023 [SPK] S1 tooling: launcher `DBG/SpikeHubActivity.java` ("FbRP Spikes") + logger that dumps every CellInfo/SignalStrength/ServiceState bandwidths/display override each second to logcat tag `FbRadioProbe-S1` and a file, in `DBG/S1RadioDump.java` (shared: `SpikeLog`, `RadioFormat`, `DisplayTracker`, `Probe`, debug `AndroidManifest.xml`; runbook `tools/spike/README.md`) → evidence `EV/S1-<device>.log`, `EV/S1-summary.md`
- [X] T024 [SPK] S2 tooling: bandwidth logger (1 s) with timestamps aligned for comparison with `adb shell dumpsys telephony.registry`, in `DBG/S2BandwidthLogger.java` (phone-side reference capture `tools/spike/s2cap.sh` via `tools/spike/spike-capture.ps1`) → evidence `EV/S2-app.log`, `EV/S2-dumpsys.txt`, `EV/S2-summary.md`
- [X] T025 [SPK] S3 tooling: minimal location-type foreground service logging fix age and cell-info age while Facebook is in front, in `DBG/S3ProbeService.java` (hosts every spike probe) and `DBG/S3LocationCellProbe.java` → evidence `EV/S3.log`, `EV/S3-summary.md`
- [X] T026 [SPK] S6 tooling: UsageStats event poller (500 ms) logging Facebook RESUMED/PAUSED with latency markers, in `DBG/S6ForegroundProbe.java` + `DBG/FbForegroundTracker.java` (reference: system event log via `tools/spike/spike-capture.ps1`) → evidence `EV/S6.log`, `EV/S6-summary.md`
- [X] T027 [SPK] S7 tooling: `requestCellInfoUpdate()` every 1 s with callback timing and change detection, in `DBG/S7CellInfoRate.java` → evidence `EV/S7.log`, `EV/S7-summary.md`
- [X] T028 [SPK] Record S1, S2, S3, S6, S7 results from pasted logs in `specs/001-fb-radio-telemetry/research.md` and adjust `plan.md` only where evidence contradicts it (depends on T023–T027 + tester logs)
- [ ] T029 [SPK] S4 tooling: prototype `SpikeVpnService` limited to Facebook packages forwarding TCP/UDP/DNS/QUIC, logging per-flow bytes and SNI/DNS host names (no payload stored), plus NetworkStatsManager bucket query, in `DBG/S4SpikeVpnService.java` → evidence `EV/S4.log`, `EV/S4-summary.md`
- [ ] T030 [SPK] S4 build-vs-reuse and license review of candidate packet forwarders in `EV/S4-license-review.md`
- [ ] T031 [SPK] S5 tooling: debug accessibility service restricted to Facebook packages logging only window class names and view-id resource names (no text) in `DBG/S5ReelsProbeService.java` → evidence `EV/S5.log`, `EV/S5-summary.md`
- [ ] T032 [SPK] Record S4 and S5 results in `research.md`; fill `app/src/main/res/raw/video_host_patterns.txt` only with hosts observed in S4; recalibrate steady-window threshold; update plan.md where contradicted (depends on T029–T031 + tester logs)

**Checkpoint**: research.md has Results for S1–S7 backed by evidence files; user stories may start.bvfnj h

---

## Phase 4: User Story 1 – Start and stop a measurement session (P1) 🎯 MVP

**Goal**: Guided consent, Start/Stop, unique session, foreground service, `app_foreground` per row.

**Independent Test**: spec.md US1 Independent Test.

### Tests for User Story 1

- [ ] T033 [P] [US1] JUnit `ForegroundDetectorTest` (event sequences → foreground state for katana and lite; 30-min background → session end per FR-003a; Usage access denied → NULL + PERMISSION_DENIED) in `TEST/collect/ForegroundDetectorTest.java`
- [ ] T034 [P] [US1] JUnit `SessionLifecycleTest` (unique UUIDs; USER_STOP; FACEBOOK_BACKGROUND_30_MIN; PROCESS_DIED closing) in `TEST/service/SessionLifecycleTest.java`
- [ ] T035 [P] [US1] Instrumented `ForegroundDetectionInstrumentedTest` on a physical phone (Usage access granted, Facebook launched via intent) in `ATEST/collect/ForegroundDetectionInstrumentedTest.java`

### Implementation for User Story 1

- [ ] T036 [P] [US1] Implement `ForegroundDetector` using UsageStatsManager events for `com.facebook.katana`/`com.facebook.lite` (polling interval from S6) for data-model.md `MeasurementRow.app_foreground` in `MAIN/collect/ForegroundDetector.java`
- [ ] T037 [US1] Implement `SessionManager` (create/close sessions, end reasons per data-model.md `SessionEntity.end_reason`, dangling-session cleanup) in `MAIN/service/SessionManager.java`
- [ ] T038 [US1] Implement `CollectionService` (foreground, type location, notification, start only from visible activity; behaviour per S3 result) in `MAIN/service/CollectionService.java`
- [ ] T039 [US1] Implement `ConsentFlow` screens: one rationale + explicit consent per item in plan §Permissions (Location precise, Phone, Notifications, Usage access, VPN, optional Accessibility), each declinable (FR-001) in `MAIN/ui/ConsentFlowActivity.java` and `app/src/main/res/layout/activity_consent.xml`
- [ ] T040 [US1] Update `MainActivity` with Start/Stop and session status in `MAIN/ui/MainActivity.java` and `app/src/main/res/layout/activity_main.xml`
- [ ] T041 [US1] Declare permissions, `<queries>` for Facebook packages and services in `app/src/main/AndroidManifest.xml` exactly per plan §Permissions (no `ACCESS_BACKGROUND_LOCATION` unless S3 requires it)

**Checkpoint**: US1 works on a phone; `ManifestGuardTest` still green.

---

## Phase 5: User Story 2 – Record complete rows at a configurable interval (P1)

**Goal**: Periodic + event rows with all 44 fields, NULL + reason everywhere.

**Independent Test**: spec.md US2 Independent Test.

### Tests for User Story 2

- [ ] T042 [P] [US2] JUnit `TimeLocationMapperTest` (timestamp/segment_start rules FR-004a; lat/lon PD vs DDNR; NAS before first segment) in `TEST/collect/TimeLocationMapperTest.java`
- [ ] T043 [P] [US2] JUnit `LteMapperTest` (rsrp, rsrq, sinr, cqi, rssi, timing_advance, cell_id, pci, band, frequency, signal_level: sentinels→NULL, NAR when not LTE, PL with coarse location, NS without service) in `TEST/collect/LteMapperTest.java`
- [ ] T044 [P] [US2] JUnit `NrMapperTest` (nr_rsrp, nr_rsrq, nr_sinr, nr_pci, nr_frequency; NAR when no NR cell; primary-cell rule FR-004b in NSA) in `TEST/collect/NrMapperTest.java`
- [ ] T045 [P] [US2] JUnit `CaClassifierTest` covering every row of spec FR-011/FR-012 and data-model.md V4 (≥2 → TRUE; 1 → FALSE; empty → NULL/NONE; display LTE_CA only → NULL/DISPLAY_INFO_INDICATOR; never TRUE from display) in `TEST/radio/CaClassifierTest.java`
- [ ] T046 [P] [US2] JUnit `DeviceBatteryMapperTest` (device_model, os_version format, battery_pct bounds/DDNR) in `TEST/collect/DeviceBatteryMapperTest.java`
- [ ] T047 [P] [US2] JUnit `SamplerTest` (1 s ticks, configurable interval, extra rows on cell/network-type/foreground change, batching, no invented rows for gaps) in `TEST/collect/SamplerTest.java`
- [ ] T048 [P] [US2] JUnit `RowAssemblerTest` (full 44-field row from snapshots; every NULL has a reason; NOT COLLECTABLE constant) in `TEST/collect/RowAssemblerTest.java`
- [ ] T049 [US2] Instrumented `TelephonySourceInstrumentedTest` on a physical phone with SIM (callbacks register without SecurityException; values or reasons present) in `ATEST/collect/TelephonySourceInstrumentedTest.java`
- [ ] T050 [US2] Instrumented `LocationSourceInstrumentedTest` (fix within 60 s outdoors; PD when revoked) in `ATEST/collect/LocationSourceInstrumentedTest.java`

### Implementation for User Story 2

- [ ] T051 [P] [US2] Implement `TimeLocationMapper` + `LocationSource` (Fused with LocationManager fallback) for data-model.md `MeasurementRow.timestamp`, `.segment_start_timestamp`, `.lat`, `.lon` in `MAIN/collect/TimeLocationMapper.java`, `MAIN/collect/LocationSource.java`
- [ ] T052 [P] [US2] Implement `TelephonySource` (per-subscription TelephonyManager for default data sub; ServiceState, DisplayInfo, CellInfo listeners; `requestCellInfoUpdate()` every tick (S7: values refresh about every 2 s); all LTE/NR signal values and signal level from the registered cell's CellInfo, no SignalStrengths listener (S1)) producing `RadioSnapshot` in `MAIN/collect/TelephonySource.java`, `MAIN/collect/RadioSnapshot.java`
- [ ] T053 [US2] Implement `LteMapper` for data-model.md `MeasurementRow.operator`, `.network_type`, `.rsrp`, `.rsrq`, `.sinr`, `.cqi`, `.signal_level`, `.timing_advance`, `.est_cell_distance`, `.rssi`, `.cell_id`, `.pci`, `.band`, `.frequency`, `.earfcn` in `MAIN/collect/LteMapper.java`
- [ ] T054 [US2] Implement `NrMapper` for data-model.md `MeasurementRow.nr_rsrp`, `.nr_rsrq`, `.nr_sinr`, `.nr_pci`, `.nr_frequency`, `.nrarfcn` in `MAIN/collect/NrMapper.java`
- [ ] T055 [P] [US2] Implement `CaClassifier` for data-model.md `MeasurementRow.ca_flag`, `.ca_source`, `.cell_bandwidths` (rules from plan; stickiness note from S2) in `MAIN/radio/CaClassifier.java`
- [ ] T056 [P] [US2] Implement `NetworkSource` (ConnectivityManager callback) for data-model.md `MeasurementRow.transport` in `MAIN/collect/NetworkSource.java`
- [ ] T057 [P] [US2] Implement `DeviceBatteryMapper` for data-model.md `MeasurementRow.device_model`, `.os_version`, `.battery_pct` in `MAIN/collect/DeviceBatteryMapper.java`
- [ ] T058 [US2] Implement `RowAssembler` combining all mappers; sets data-model.md `MeasurementRow.session_id`, `.sync_state` (PENDING), `.schema_version` (1), `.null_reasons`; rate/watch/cdn fields NULL with NAS/PD until US3/US4 in `MAIN/collect/RowAssembler.java`
- [ ] T059 [US2] Implement `Sampler` (single-thread ScheduledExecutorService, interval setting, event ticks, batched Room writes every 10 rows/10 s) and wire into `CollectionService` in `MAIN/collect/Sampler.java`
- [ ] T060 [US2] Implement sampling-interval setting (default 1000 ms) in `MAIN/ui/SettingsActivity.java` and `app/src/main/res/layout/activity_settings.xml`
- [ ] T061 [US2] Handle permission revoked mid-session (FR-020) and no SIM/airplane mode (NS) paths in `MAIN/collect/PermissionState.java`

**Checkpoint**: US1 + US2 = MVP data collection; `testDebugUnitTest` and `assembleDebug` green.

---

## Phase 6: User Story 3 – Estimate the video data rate (P2)

**Goal**: `estimated_bitrate_kbps` with `bitrate_source`/`bitrate_confidence` only while Facebook is
in front.

**Independent Test**: spec.md US3 Independent Test.

### Tests for User Story 3

- [ ] T062 [P] [US3] JUnit `RateEstimatorTest` (FR-014, FR-015a–c, data-model.md V5–V7: tier selection, tier1 never emitted, 5 s smoothing, steady-window rule, Wi-Fi cap, NAS/PD/DDNR reasons, empty host list → never high) in `TEST/rate/RateEstimatorTest.java`
- [ ] T063 [P] [US3] JUnit `SniParserTest` and `DnsParserTest` on captured ClientHello/DNS byte fixtures (host only, no payload retained) in `TEST/rate/vpn/SniParserTest.java`, `TEST/rate/vpn/DnsParserTest.java`
- [ ] T064 [US3] Instrumented `VpnForwardingInstrumentedTest` (Facebook reachable through VPN; counters increase) on a physical phone in `ATEST/rate/VpnForwardingInstrumentedTest.java`

### Implementation for User Story 3

- [ ] T065 [P] [US3] Implement `Tier3CounterSource` (TrafficStats total/mobile Rx deltas) in `MAIN/rate/Tier3CounterSource.java`
- [ ] T066 [P] [US3] Implement `SniParser` and `DnsParser` in `MAIN/rate/vpn/SniParser.java`, `MAIN/rate/vpn/DnsParser.java`
- [ ] T067 [US3] Implement `ProbeVpnService` + forwarder per S4 decision (addAllowedApplication for installed Facebook packages; TCP/UDP/DNS/QUIC forwarding; per-flow downlink counters; no payload storage) in `MAIN/rate/vpn/ProbeVpnService.java`, `MAIN/rate/vpn/Forwarder.java`
- [ ] T068 [US3] Implement `RateEstimator` for data-model.md `MeasurementRow.estimated_bitrate_kbps`, `.bitrate_source`, `.bitrate_confidence` in `MAIN/rate/RateEstimator.java`
- [ ] T069 [US3] Handle "another VPN active" and VPN declined (fallback tier3 or none with reason; tester message) in `MAIN/rate/VpnAvailability.java`
- [ ] T070 [US3] Wire rate fields into `RowAssembler` in `MAIN/collect/RowAssembler.java`

---

## Phase 7: User Story 4 – Approximate watch time and CDN host (P2)

**Goal**: `watch_duration_s` + basis; `cdn_host` host name only.

**Independent Test**: spec.md US4 Independent Test.

### Tests for User Story 4

- [ ] T071 [P] [US4] JUnit `WatchTimeTrackerTest` (accumulates only while foreground / Reels visible; basis recorded; segment resets per FR-004a) in `TEST/watch/WatchTimeTrackerTest.java`
- [ ] T072 [P] [US4] JUnit `CdnHostSelectorTest` (host name only per data-model.md V8; NULL + PD/DDNR) in `TEST/rate/CdnHostSelectorTest.java`

### Implementation for User Story 4

- [ ] T073 [P] [US4] Implement `WatchTimeTracker` for data-model.md `MeasurementRow.watch_duration_s`, `.watch_duration_basis`, `.segment_start_timestamp` in `MAIN/watch/WatchTimeTracker.java`
- [ ] T074 [US4] Implement optional `ReelsAccessibilityService` only if S5 succeeded (Facebook packages only, window class/view-id only, no text) with config `app/src/main/res/xml/reels_accessibility.xml`, in `MAIN/watch/ReelsAccessibilityService.java`; if S5 failed, record "not built" in research.md instead
- [ ] T075 [P] [US4] Implement `CdnHostSelector` (dominant Facebook downlink flow host per window) for data-model.md `MeasurementRow.cdn_host` in `MAIN/rate/CdnHostSelector.java`
- [ ] T076 [US4] Wire watch and cdn fields into `RowAssembler` in `MAIN/collect/RowAssembler.java`

---

## Phase 8: User Story 5 – Export CSV and availability report (P3)

**Goal**: SAF export of CSV + report; rows become EXPORTED; session deletion.

**Independent Test**: spec.md US5 Independent Test.

### Tests for User Story 5

- [ ] T077 [P] [US5] JUnit `CsvWriterTest` against contracts/csv-schema.md (50-column header order, empty = NULL, quoting, booleans/enums, locale-independent decimals, CRLF) in `TEST/export/CsvWriterTest.java`
- [ ] T078 [P] [US5] JUnit `AvailabilityReportTest` (44 lines in dictionary order, percentages = recount, most frequent reason, NOT COLLECTABLE wording, CA "reported" note, static derived-field declarations) in `TEST/export/AvailabilityReportTest.java`
- [ ] T079 [US5] Instrumented `ExportInstrumentedTest` (write via SAF to a test document; sync_state EXPORTED; failure leaves PENDING) in `ATEST/export/ExportInstrumentedTest.java`

### Implementation for User Story 5

- [ ] T080 [P] [US5] Implement `CsvWriter` per contracts/csv-schema.md in `MAIN/export/CsvWriter.java`
- [ ] T081 [P] [US5] Implement `AvailabilityReport` per contracts/csv-schema.md in `MAIN/export/AvailabilityReport.java`
- [ ] T082 [US5] Implement export flow (ACTION_CREATE_DOCUMENT ×2, then mark data-model.md `MeasurementRow.sync_state` EXPORTED) in `MAIN/ui/ExportActivity.java`
- [ ] T083 [US5] Implement session list with delete-one (confirmation) and delete-all (FR-028) in `MAIN/ui/SessionListActivity.java`

---

## Phase 9: User Story 6 – Live screen with per-field availability (P3)

**Goal**: Live values + availability indicator for all 44 fields.

**Independent Test**: spec.md US6 Independent Test.

- [ ] T084 [P] [US6] JUnit `LiveFieldFormatterTest` (44 entries in order; NULL shows reason; NOT COLLECTABLE label; CA label says "reported") in `TEST/ui/LiveFieldFormatterTest.java`
- [ ] T085 [US6] Implement `LiveFieldFormatter` using `DataDictionary` labels in `MAIN/ui/LiveFieldFormatter.java`
- [ ] T086 [US6] Implement `LiveActivity` (RecyclerView, refresh at sampling interval, permission-revoked warning) in `MAIN/ui/LiveActivity.java` and `app/src/main/res/layout/activity_live.xml`

---

## Phase 10: Field Validation on Device

**Purpose**: Prove behaviour on a real non-rooted phone (constitution IX). Each task exports a
session and checks the stored row, the live screen and the CSV.

- [ ] T087 [P] [VAL] Prove data-model.md `MeasurementRow.reel_number` is NULL with NOT_COLLECTABLE_NON_ROOT in every row, shown as "Not collectable on a non-rooted phone" in UI and CSV report → `EV/VAL-reel_number.md`
- [ ] T088 [P] [VAL] Same proof for `MeasurementRow.reel_duration` → `EV/VAL-reel_duration.md`
- [ ] T089 [P] [VAL] Same proof for `MeasurementRow.current_quality_label` → `EV/VAL-current_quality_label.md`
- [ ] T090 [P] [VAL] Same proof for `MeasurementRow.buffer_health_s` → `EV/VAL-buffer_health_s.md`
- [ ] T091 [P] [VAL] Same proof for `MeasurementRow.max_resolution` → `EV/VAL-max_resolution.md`
- [ ] T092 [P] [VAL] Same proof for `MeasurementRow.reel_url` → `EV/VAL-reel_url.md`
- [ ] T093 [P] [VAL] Same proof for `MeasurementRow.playing_bitrate_kbps` → `EV/VAL-playing_bitrate_kbps.md`
- [ ] T094 [VAL] Prove CA wording rules: grep source, resources, CSV and report for "active" near carrier aggregation (0 hits); three CA and three non-CA 5-minute runs compared with dumpsys → `EV/VAL-ca.md`
- [ ] T095 [VAL] Validate DIRECT, DEVICE-DEPENDENT and DERIVED fields per guide §8 validation protocol on ≥ 2 phones; SC-001 row count; SC-004 stalls; SC-008 battery; SC-007 time from first launch to a running session (< 3 min, timed with a tester who follows only the in-app guidance) → `EV/VAL-fields.md`
- [ ] T096 [VAL] Write per-field validation note (VERIFIED / PARTIAL / UNVERIFIED + evidence) for all 44 fields in `specs/001-fb-radio-telemetry/validation.md`

---

## Phase 11: Polish & Cross-Cutting Concerns

- [ ] T097 [P] Remove or gate any spike-only code paths from release; confirm `DBG/` not in release APK
- [ ] T098 [P] Overhead pass: sampler tick timing < 50 ms, batched writes, no wake locks beyond FGS
- [ ] T099 Run quickstart.md end to end and update it with real commands/paths
- [ ] T100 Final `./gradlew testDebugUnitTest assembleDebug lint` and merged-manifest check for forbidden permissions
- [ ] T101 [P] Dependency audit (FR-027, constitution VI): `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` contains no advertising/analytics/crash-reporting SDK; result in `EV/VAL-dependencies.md`
- [ ] T102 [P] Privacy audit (FR-025, FR-018): review `MeasurementRow`, VPN and accessibility code to confirm only dictionary + supporting fields are stored, no payload bytes are persisted or logged, and no on-screen text is read; result in `EV/VAL-privacy.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (1)** → **Foundational (2)** → **Spikes (3)** → user stories.
- Foundational work is pure Java and does not depend on spike results, so it runs before the
  spikes (guide implement phase 8a); every task that relies on device behaviour is after Phase 3.
- Spike sub-order: T023–T027 (tooling) → tester logs → T028; T029–T031 → tester logs → T032.
  T029–T032 may start after T028 (guide phase 8c).
- **US1 (4)** and **US2 (5)** need T028 (S3, S6, S7 results). **US3 (6)** and **US4 (7)** need
  T032 (S4, S5 results). **US5 (8)** and **US6 (9)** need US2 rows.
- **Validation (10)** needs US1–US6. **Polish (11)** last.

### User Story Dependencies

- US1: after Phase 3. US2: after Phase 3; uses `CollectionService` from US1 (T038) to run.
- US3, US4: after US2 (`RowAssembler`). US5, US6: after US2.

### Spike-dependent tasks (must not run before the named spike)

| Task | Needs |
|---|---|
| T036 ForegroundDetector polling | S6 (T028) |
| T038 CollectionService, T041 manifest background-location decision | S3 (T028) |
| T052 TelephonySource cadence | S7, S1 (T028) |
| T055 CaClassifier stickiness note | S2 (T028) |
| T067 ProbeVpnService, T068 confidence threshold, T075 CdnHostSelector | S4 (T032) |
| T074 ReelsAccessibilityService | S5 (T032) |

### Parallel Opportunities

- Phase 2: T006, T007, T013, T017, T019, T021 and their tests in parallel.
- Phase 3: T023–T027 tooling in parallel; T029–T031 in parallel.
- US2: mapper tests T042–T048 in parallel; T051, T052, T055–T057 in parallel.
- Phase 10: T087–T093 in parallel.

## Parallel Example: User Story 2

```text
Task: "JUnit LteMapperTest in TEST/collect/LteMapperTest.java"
Task: "JUnit NrMapperTest in TEST/collect/NrMapperTest.java"
Task: "JUnit CaClassifierTest in TEST/radio/CaClassifierTest.java"
Task: "Implement CaClassifier in MAIN/radio/CaClassifier.java"
Task: "Implement DeviceBatteryMapper in MAIN/collect/DeviceBatteryMapper.java"
```

## Implementation Strategy

### MVP First (US1 + US2)

1. Phase 1 + 2 (implement 8a) → review.
2. Phase 3 spikes S1, S2, S3, S6, S7 (8b) and S4, S5 (8c) with tester evidence.
3. US1 + US2 (8d) → validate on phone.
4. US3, US4 → US5, US6 + Phase 10 validation (8e).

### Field-group coverage (guide requirement)

| Field group | Implementation | JUnit | Instrumented |
|---|---|---|---|
| time/location | T051 | T042 | T050 |
| telephony LTE | T052, T053 | T043 | T049 |
| telephony NR | T052, T054 | T044 | T049 |
| bandwidths and CA rules | T055 | T045 | T094 |
| EARFCN/NRARFCN conversion | T019 | T020 | – |
| foreground detection | T036 | T033 | T035 |
| battery/device | T057 | T046 | T095 |
| video-rate estimate | T065–T068 | T062, T063 | T064 |
| CSV export | T080, T082 | T077 | T079 |
| availability report | T081 | T078 | T079 |

## Notes

- No task collects a NOT COLLECTABLE field; Phase 10 proves they stay NULL.
- Commit after each task or logical group; stop at each checkpoint.
