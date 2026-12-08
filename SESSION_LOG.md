# FbRadioProbe – Session Log (2026-12-06)

A record of the work done with Claude Code in this folder, kept in case the chat history is lost.
It covers what was asked, what was decided, what was built, how to rebuild it, and what comes next.
The source of truth for the project is still
[SpecKit_Facebook_Telemetry_Android_Guide.md](SpecKit_Facebook_Telemetry_Android_Guide.md).

---

## 1. What was asked and answered

| # | Request / question | Answer |
|---|---|---|
| 1 | Read the guide and list the steps Claude will follow | Plan given: Phase 0 setup → Spec Kit steps 1–7 → implement 8a–8e, with the guide's hard rules |
| 2 | Android project: create in Android Studio or write by hand? | **Claude writes it by hand** |
| 3 | Where does the project live? | **This folder, "My speckit trial"** (no subfolder) |
| 4 | Who runs the `/speckit-*` commands? | **Claude runs everything** |
| 5 | Constitution had no reason code for "NULL because a precondition is not met" | **Add a 7th code `NOT_APPLICABLE_STATE`** (constitution amended to v1.1.0) |
| 6 | How to get the Android SDK? | **User installs Android Studio**; Claude ran steps 6–7 meanwhile |
| 7 | Apply analyze fixes C1–C5? | **Yes**, applied |
| 8 | Android Studio is installed – how will it be used? | See §4 below; implement phase 8a was then completed |
| 9 | Save everything to a .md file | This file |

Hard rules applied throughout (from the guide and constitution): non-root only; public SDK APIs
only (no hidden APIs, no reflection into framework internals, no `ServiceState.toString()`
parsing); never `READ_PRECISE_PHONE_STATE`, `READ_PRIVILEGED_PHONE_STATE`, `MODIFY_PHONE_STATE` or
signature permissions; every NULL has a reason code, never 0; carrier aggregation is "reported",
never "active"; the 7 NOT COLLECTABLE fields are never claimed; spike evidence only from the
tester's real phone, never invented.

---

## 2. Environment found on this PC

| Item | Value |
|---|---|
| OS | Windows 11 Pro |
| Git | 2.45.1 |
| Python | 3.13.3 |
| uv | 0.13.9 |
| Spec Kit CLI (`specify`) | 1.4.2 (was already installed) |
| Java on PATH | Oracle 25 (also JDK 21 in `%USERPROFILE%\.jdks\ms-21.0.7`, unused) |
| Android Studio | 2026.2.2, `C:\Program Files\Android\Android Studio` (installed by user mid-session) |
| Build JDK | Studio JBR, OpenJDK 25: `C:\Program Files\Android\Android Studio\jbr` |
| Android SDK | `%LOCALAPPDATA%\Android\Sdk` – platform android-37, build-tools 36.0.0, adb 37.0.3 |
| AGP bundled with Studio | 9.5.3 (read from `plugins/android/lib/libagp-version.jar`) |
| Gradle (cached) | 9.7.1 and 9.8.1 in `%USERPROFILE%\.gradle\wrapper\dists` |

Notes:
- `specify init` failed first with "claude not found" (Claude runs inside the VS Code extension, so
  no `claude` executable is on PATH). Fixed with `--ignore-agent-tools`.
- Spec Kit 1.4.2 installs **skills** (`.claude/skills/speckit-*`), spelled `/speckit-specify` etc.
  They only load in a new Claude Code session; in this session Claude read each `SKILL.md` and
  followed it manually, which is equivalent.

---

## 3. Everything done, step by step

### Phase 0 – Setup
1. Checked tools (see §2). adb/SDK missing at that time.
2. Wrote the Android skeleton by hand: `settings.gradle`, `build.gradle`,
   `gradle/libs.versions.toml`, `gradle.properties`, `app/build.gradle`, `AndroidManifest.xml`,
   `MainActivity.java`, layout, strings, theme, `.gitignore`. Package `com.example.fbradioprobe`,
   minSdk 31, Java 17, ViewBinding.
3. `git init` + first commit.
4. `specify init --here --force --non-interactive --ignore-agent-tools --integration claude --script ps`
   → `.specify/` and `.claude/skills/` created; committed.
5. Created feature branch **`001-fb-radio-telemetry`** and `.specify/feature.json`
   (`specs/001-fb-radio-telemetry`). (No git extension installed, so the branch was made by hand.)

### Step 1 – Constitution (`.specify/memory/constitution.md`)
- 9 principles with MUST/MUST NOT: I Non-Root Only, II Truthful Data, III Measured vs Derived vs
  Estimated, IV Carrier Aggregation Honesty, V Public APIs Only, VI Privacy and Consent, VII Low
  Overhead, VIII Engineering Standards, IX Verification Before Claims.
- Sections: Additional Constraints (forbidden permissions list, allowed access list), Development
  Workflow & Quality Gates, Governance (versioning, amendments).
- v1.0.0 ratified 2026-12-06; **amended to v1.1.0** later the same day to add reason code
  `NOT_APPLICABLE_STATE`.
- Reason codes (final, 7): `NOT_COLLECTABLE_NON_ROOT`, `PERMISSION_DENIED`, `PERMISSION_LIMITED`,
  `DEVICE_DID_NOT_REPORT`, `NOT_APPLICABLE_RAT`, `NO_SERVICE`, `NOT_APPLICABLE_STATE`.

### Step 2 – Specify (`specs/001-fb-radio-telemetry/spec.md`)
- 6 user stories: US1 start/stop session (P1), US2 record complete rows (P1), US3 video data-rate
  estimate (P2), US4 watch time + CDN host (P2), US5 CSV + availability report export (P3),
  US6 live screen (P3).
- Functional requirements FR-001…FR-028 (with sub-items 003a, 004a, 004b, 015a–c).
- Success criteria SC-001…SC-008.
- 44-field data dictionary in the guide's Section 3 order; script-verified split
  DIRECT 11 / GENERATED 5 / DEVICE-DEPENDENT 16 / DERIVED OR ESTIMATED 5 / NOT COLLECTABLE 7.
- Spec-quality checklist `checklists/requirements.md`: 16/16 pass.

### Step 3 – Clarify (7 answers, all the guide's recommended defaults)
| Topic | Decision |
|---|---|
| timestamp vs segment_start_timestamp | timestamp = UTC epoch ms when sampled; segment_start_timestamp = UTC epoch ms when the current watch segment started (reset when Facebook returns to foreground or Reels screen changes, if detectable) |
| sync_state | PENDING (default), EXPORTED after CSV export; UPLOADED/FAILED reserved, never set in v1 |
| bitrate tiers / confidence | tier1 reserved, never emitted; tier2 = VPN per-flow; tier3 = device-wide counters; none. High only for tier2 + steady window + Facebook foreground + video host matched |
| Sampling model | Periodic 1 s + extra row on cell change, network-type change, Facebook foreground/background change |
| LTE vs NR | Generic fields = registered primary cell (LTE anchor in NSA); `nr_*` = NR cell when reported |
| Session boundaries | Start on tap; end on Stop or after 30 min of Facebook in background |
| Wi-Fi | Keep rows, transport = WIFI, cellular fields if still reported, estimates tier3 max with low confidence |

Note: Spec Kit's clarify limit is 5 questions; all 7 were recorded because the guide requires them.

### Step 4 – Plan
Files: `plan.md`, `research.md`, `data-model.md`, `contracts/data-dictionary.md`,
`contracts/csv-schema.md`, `quickstart.md`.
- Stack: Java 17, single module `app`, AndroidX, ViewBinding, Material, Room (annotationProcessor),
  Play services Location, JUnit 4 + instrumented tests.
- Runtime: foreground service type `location` started only from the visible activity;
  single-thread `ScheduledExecutorService` ticks; pure-Java `RowAssembler`, `CaClassifier`,
  `RateEstimator`, `ChannelConverter`, `SentinelMapper`.
- CA rules: `getCellBandwidths()` ≥2 → TRUE; 1 → FALSE; empty → NULL/NONE; display override
  `LTE_CA`/`LTE_ADVANCED_PRO` only → NULL/DISPLAY_INFO_INDICATOR (never TRUE).
- Supporting columns grew from 4 to **6** (`earfcn`, `nrarfcn` added so raw channels are kept);
  spec updated accordingly. CSV = 50 columns.
- API facts checked on developer.android.com (research.md §1), e.g. `CellInfoListener` needs
  READ_PHONE_STATE + ACCESS_FINE_LOCATION; `getServiceState()` needs READ_PHONE_STATE +
  ACCESS_COARSE_LOCATION; `PhysicalChannelConfigListener` needs READ_PRECISE_PHONE_STATE
  (forbidden); `TrafficStats.getUidRxBytes()` returns UNSUPPORTED for other apps; a location FGS
  cannot start from background; `TelephonyDisplayInfo` has a public `OVERRIDE_NETWORK_TYPE_LTE_CA`
  documented as "for branding/visualization only". API levels were not shown on the pages; all
  used APIs are ≤ API 30 per the guide and lint `NewApi` (error) checks it.
- Research spikes S1–S7 defined with empty Results sections and evidence file names under
  `specs/001-fb-radio-telemetry/evidence/`.

### Step 5 – Checklist (`checklists/data-integrity.md`, 30 items)
Review result 30/30 after fixes. Gaps fixed: 5G NSA bandwidth mixing caveat; bandwidth
lag/stickiness caveat; complete permissions table in plan; FR-028 data retention/deletion;
Meta terms/ethics/data-protection assumption; source + confidence for every derived field
(contract table); video-host pattern list empty until S4; steady-window threshold provisional;
SC-004 quantified (≤ 1 extra stall per 10 min); SC-008 battery drop per 10 min. CHK028 resolved
by the `NOT_APPLICABLE_STATE` decision.

### Step 6 – Tasks (`tasks.md`)
102 tasks after remediation: Phase 1 Setup T001–T005; Phase 2 Foundational T006–T022; Phase 3
Spikes T023–T032 (blocking all stories); US1 T033–T041; US2 T042–T061; US3 T062–T070; US4
T071–T076; US5 T077–T083; US6 T084–T086; Field validation T087–T096 (one task per NOT
COLLECTABLE field + CA wording + fields + validation.md); Polish T097–T102. Foundational work
(pure Java, spike-independent) runs before the spikes, matching the guide's phase 8a.

### Step 7 – Analyze (read-only report)
No CRITICAL findings. Findings and fixes (applied on request):
| ID | Severity | Finding | Fix |
|---|---|---|---|
| C1 | HIGH | T010 cited the 44 columns as a range; NOT COLLECTABLE fields not named | Named explicitly in T010 and T015 |
| C2 | HIGH | T009 cited `SessionEntity.*` | All 8 fields named |
| C3 | MEDIUM | No task verifies "no ads/analytics SDKs" | New T101 dependency audit |
| C4 | MEDIUM | SC-007 (launch → session < 3 min) untested | Added to T095 |
| C5 | MEDIUM | No audit of "collect only dictionary fields" | New T102 privacy audit |
| I1 | LOW | signal_level source differed (plan vs contract) | Contract clarified |
| U1 | LOW | T004 vague | Made concrete |

### Implement phase 8a (T001–T022) – DONE
- `gradle/libs.versions.toml`: AGP 9.5.3, appcompat 1.7.1, material 1.13.0, constraintlayout 2.2.1,
  Room 2.7.2, play-services-location 21.3.0, JUnit 4.13.2.
- `app/build.gradle`: compileSdk/targetSdk 37, minSdk 31, Java 17, ViewBinding, Room schema export
  to `app/schemas/`, lint NewApi as error.
- Gradle wrapper 9.8.1 generated; `local.properties` with `sdk.dir` (git-ignored);
  `.gitattributes` keeps `gradlew` LF.
- Code (`app/src/main/java/com/example/fbradioprobe/`):
  - `data/enums/*` – NullReason (7), AvailabilityClass, BitrateSource, BitrateConfidence, CaSource,
    SyncState, Transport, WatchDurationBasis, EndReason
  - `data/DataDictionary.java` – 44 fields + 6 supporting, labels ("reported", "Not collectable on
    a non-rooted phone")
  - `data/SessionEntity`, `MeasurementRow`, `SessionDao`, `MeasurementDao`, `AppDatabase`
  - `collect/NullableValue`, `collect/RowBuilder` (enforces V1/V2)
  - `radio/SentinelMapper`, `radio/ChannelConverter` (36.101 / 38.104), `radio/CellDistance`
  - `export/JsonMini` (null_reasons JSON)
  - empty packages `rate`, `rate/vpn`, `watch`, `service`, `ui`; debug `spike` package
- Tests (`app/src/test/...`): ManifestGuardTest 1, RowBuilderTest 8, DataDictionaryTest 4,
  JsonMiniTest 4, CellDistanceTest 2, ChannelConverterTest 6, SentinelMapperTest 4 →
  **29 tests, 0 failures**. `assembleDebug` succeeds. Room schema: `session` 8 columns,
  `measurement_row` 51 columns (row_id + 44 + 6).
- Caveat: the LTE/NR band tables were typed from the 3GPP specs and are UNVERIFIED on a device
  until field validation (T095).

---

## 4. How Android Studio is used

| Studio component | Use |
|---|---|
| Bundled AGP 9.5.3 | Pinned in `gradle/libs.versions.toml` |
| Cached Gradle 9.8.1 | Wrapper generated from it |
| SDK platform android-37 | compileSdk / targetSdk 37 (minSdk 31) |
| JBR (OpenJDK 25) | `JAVA_HOME` for builds; app targets Java 17 |
| SDK path | `local.properties` |
| adb | Install app and collect spike logs from the phone |

The folder can also be opened directly in Android Studio.

---

## 5. Commands to rebuild / test

```powershell
# PowerShell, from the project folder
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
.\gradlew.bat installDebug                 # phone connected, USB debugging on
.\gradlew.bat connectedDebugAndroidTest    # instrumented tests on the phone
```

Spec Kit commands (in a new Claude Code session opened in this folder):
`/speckit-constitution`, `/speckit-specify`, `/speckit-clarify`, `/speckit-plan`,
`/speckit-checklist`, `/speckit-tasks`, `/speckit-analyze`, `/speckit-implement`.

---

## 6. Git history (branch `001-fb-radio-telemetry`)

```text
8959809  Initial Android project skeleton (Java, minSdk 31, com.example.fbradioprobe)
9b184b4  Add Spec Kit scaffolding (claude integration, PowerShell scripts)
71eccf5  docs: ratify constitution v1.0.0 (non-root, truthful data, CA honesty, public APIs)
898cb8a  spec: FbRadioProbe feature spec with 44-field data dictionary
b20e3fa  spec: record clarifications (timestamps, sync_state, bitrate tiers, sampling, LTE/NR, session, Wi-Fi)
376b60a  plan: Java/Android design, research spikes S1-S7, data model, contracts, quickstart
c22fe96  checklist: data-integrity requirements-quality checklist (30 items)
4f5e787  checklist review: fix 8 requirement gaps; OI-1 open
c9d23af  docs: amend constitution to v1.1.0 (add NOT_APPLICABLE_STATE reason code); resolve OI-1
a5e746c  tasks: 100 tasks (setup, foundational, spikes S1-S7, US1-US6, field validation, polish)
7f6796e  tasks: apply analyze remediation C1-C5, I1, U1
417830d  build: pin AGP 9.5.3, Gradle 9.8.1 wrapper, compileSdk/targetSdk 37, Room, Play services location
24f6bee  implement 8a: foundational data model, dictionary, null-reason enforcement, channel conversion + 29 JUnit tests
```

---

## 7. Key files

| File | Content |
|---|---|
| `SpecKit_Facebook_Telemetry_Android_Guide.md` | Original guide (source of truth) |
| `.specify/memory/constitution.md` | Constitution v1.1.0 |
| `specs/001-fb-radio-telemetry/spec.md` | Spec, clarifications, 44-field dictionary |
| `specs/001-fb-radio-telemetry/plan.md` | Design, APIs, permissions table, CA/rate rules, Constitution Check |
| `specs/001-fb-radio-telemetry/research.md` | API verification, decisions D1–D7, spikes S1–S7 |
| `specs/001-fb-radio-telemetry/data-model.md` | Room entities, enums, validation rules V1–V9 |
| `specs/001-fb-radio-telemetry/contracts/data-dictionary.md` | Per-field class, source, NULL rule, CSV position, labels |
| `specs/001-fb-radio-telemetry/contracts/csv-schema.md` | CSV and availability-report format |
| `specs/001-fb-radio-telemetry/quickstart.md` | Build, install, grant access, run, validate |
| `specs/001-fb-radio-telemetry/tasks.md` | 102 tasks, T001–T027 marked done |
| `specs/001-fb-radio-telemetry/checklists/` | requirements.md (16/16), data-integrity.md (30/30) |

---

## 8. Where things stand and what comes next

**Done:** Setup, Spec Kit steps 1–7, analyze fixes, implement phase 8a (T001–T022).

**Phase 8b, tooling done 2026-12-07 (T023–T027):**
- Test phone: Samsung Galaxy A72 (SM-A725F), Android 14 (UP1A.231005.007.A725FXXSBFYC1), dual SIM
  (slot 1 in service on LTE, slot 2 out of service). It is 4G only, so `nr_*` stays NULL /
  `NOT_APPLICABLE_RAT`. Facebook `com.facebook.katana` 589.0.0.103.55 is in user 0. Secure Folder
  is user 150: always pass `pm ... --user 0`, and use Facebook from the normal home screen.
- Debug-only tools in `app/src/debug/` (debug `AndroidManifest.xml` + `spike/` package):
  `SpikeHubActivity` (launcher "FbRP Spikes"), `S3ProbeService` (location-type FGS that hosts every
  probe, one at a time, auto-stop after 20 min), `S1RadioDump`, `S2BandwidthLogger`,
  `S3LocationCellProbe`, `S6ForegroundProbe` + `FbForegroundTracker`, `S7CellInfoRate`, plus
  shared `SpikeLog`, `RadioFormat` (public getters only), `DisplayTracker`, `Probe`. Logs go to
  `files/spike/*.log` (app-private) and to logcat tag `FbRadioProbe-S*`. Line format:
  `wall_ms elapsed_ms KIND key=value...`.
- PC tools in `tools/spike/`: `README.md` (tester runbook), `spike-capture.ps1 -Spike S2|S6
  -Action start|stop` (runs on the phone: `s2cap.sh` = dumpsys telephony.registry about every
  second; S6 = system event log, filtered to Facebook lines), `pull-spike-logs.ps1` (run-as copy to
  `specs/001-fb-radio-telemetry/evidence/`).
- Build: assembleDebug OK, 29 unit tests pass, lintDebug 0 errors. Installed on the A72.
- adb facts checked on the A72: `dumpsys telephony.registry` is readable (it showed
  mCellBandwidths `[20000, 20000, 10000]` with override `LTE_CA`); `logcat -b events` has
  `wm_set_resumed_activity`; `run-as` works; awk, pkill and nohup are present.

**Tester runs on 2026-12-08 (A72, phone clock; file name = start time):**
- `S1-SM-A725F-20261208-092234.log`: S1 **INDOORS (run B)**, per the tester. About 10 min. Network icon 4G+ (tester).
- `S1-SM-A725F-20261208-102222.log`: S1 **OUTDOORS (run A)**, per the tester. Network icon 4G+ (screenshot at 10:34). About 13 min
  (10:22:22 to about 10:35). No `END` line: the run was cut off by a debug reinstall, but every
  line up to then was flushed and is valid.
- `S2-SM-A725F-20261208-093412.log`: S2 first attempt, **do not use as the S2 run**. Airplane mode
  came at about 19 min, not 10, and the PC capture never ran. It is still useful as an
  observation: `getCellBandwidths()` was `[]` for about 18 min while the override was LTE_CA, and
  it only showed `[20000,20000,20000]` after re-registering from airplane mode.
- `S2-SM-A725F-20261208-100959.log` + `evidence/S2-dumpsys-20261208-102159.txt` (854 KB): **the valid S2 run**,
  stopped by the user at about 10:22.
- `S3-SM-A725F-20261208-143255.log`: **the valid S3 run**, about 12 min, `END reason=user_stop`,
  no ERR lines, no gaps in the 1 s loop. Phases from the log: Facebook RESUMED 14:33:03 to PAUSED
  14:43:05 (10 min in front); Home, unlocked, until about 14:44:05; locked until about 14:45:05;
  then stopped. First check (Claude): fixes and cell info kept flowing in every phase without
  ACCESS_BACKGROUND_LOCATION; importance 125 (foreground service) throughout. With Facebook in
  front: 280 fused fixes in 592 s (about 1 per 2 s, although 1 s was requested), fix age avg 2.8 s
  and max 10.6 s, accuracy avg 21 m; passive cell-info callback about every 2 s (age max 2.1 s);
  requestCellInfoUpdate answers in about 27 ms with a registered-cell age under 2 s. Background
  (unlocked): about 1 fix/s. Locked: fixes slowed to one every few seconds (age up to 8.7 s), and
  cell-info callbacks came about every 6 s (registered-cell age up to 9.2 s). The place (indoors or
  outdoors) was not stated yet.
- Data check of the pulled files (Claude, before T028). No gaps, no ERR lines, clocks monotonic.
  Points to carry into the summaries:
  - S1 indoors: the first 154 ticks (09:22:34 to 09:25:11) returned an EMPTY cell list (n=0), then
    normal. Cause not known yet (asked the tester whether Location was switched off at the start).
  - S1 both runs: `cqi` and CellIdentity `bw_khz` are ALWAYS unavailable (2147483647) on the A72.
    Neighbour cells never have ci/tac (expected). rssnr is unavailable for all neighbours but
    available in 100% of serving-cell rows (an earlier count wrongly treated rssnr=-1 dB as missing).
  - S1 outdoors: serving-cell `rssi` = -51 in 89% of rows, which is the top of the valid range
    (-113..-51), so it looks capped. Treat high RSSI as ">= -51", not exact.
  - S1: `getSignalStrength()` is stale (age p50 4.9 s, max 59 s indoors) and its level often
    differs from CellInfo's level (4 vs 3). Use requestCellInfoUpdate CellInfo, not
    getSignalStrength, for rsrp/rsrq/level.
  - S2 valid run: the app's 1 s values match dumpsys within about 1 s. Key finding:
    `getCellBandwidths()` was `[]` from 10:13:32 to 10:20:52 (about 7 min, covering the Reels
    periods) although dumpsys showed 3 serving physical channels and LTE_CA. So an empty list
    does NOT mean "no CA"; it means unknown (NULL). The LTE_CA display override flaps often
    (some flips last under 1 s). Airplane mode on 10:20:21 for 30 s, stopped 10:22:04.
  - S3: the first 15 EV lines are events from BEFORE the run started (the usage-events query looks
    back in time). Ignore EV lines with ev_ms earlier than the HEADER time.
  - Pulled .log files have CRLF line endings (written by PowerShell); S2-dumpsys-*.txt has LF.
    Harmless for analysis.
- `S6-SM-A725F-20261208-175816.log` (reference file no longer kept, see the next entry; it had 168 Facebook lines; the PC capture
  was stopped by Claude at about 18:05, after the run): S6 run 17:58:16 to 18:02:39,
  `END reason=user_stop`, no ERR. Only **10** switches into Facebook (runbook asked for 20), each
  visit 8 to 16 s. Every switch was detected, none missed, no false ones. Delay vs the system log:
  Facebook in front (`wm_set_resumed_activity` to STATE fb_fg=1) median 0.52 s, max 1.66 s (the
  first, cold start: the usage event itself showed up 1.6 s late); Facebook left
  (`wm_on_top_resumed_lost_called` to STATE fb_fg=0) median 0.24 s, max 0.54 s. Facebook's only
  activity in the system log was `com.facebook.katana.LoginActivity`, so check with the tester
  whether the feed was showing (logged in).
- `S6-SM-A725F-20261208-181427.log` + `evidence/S6-events-20261208-182259.txt`: **the valid S6
  run** (second try), 18:14:27 to 18:23:01, `END reason=user_stop`, no ERR. 21 real visits to
  Facebook (6.7 to 15.8 s each) plus 3 sub-second blips when Facebook switched between its own
  screens. Facebook showed `immersiveactivity.ImmersiveActivity` / `ImmersivePortraitActivity`
  (Reels viewer), so it was logged in. All 21 entries and 21 exits detected. Delay vs the system
  log (`wm_on_top_resumed_gained/lost_called`), 20 visits after the bug window: in median 0.29 s
  (worst 0.52 s), out median 0.31 s (worst 0.56 s). The first run's reference file was overwritten by this one (capture files now get
  a timestamp); its numbers are kept above. **Bug found and fixed**: at 18:14:31 Facebook moved
  from ImmersivePortraitActivity to ImmersiveActivity; the old screen's STOPPED arrived after the
  new screen's RESUMED, and the tracker reported Facebook NOT in front for 9.3 s while it was.
  `FbForegroundTracker.State` now tracks the resumed Facebook activity class and ignores
  PAUSED/STOPPED of older Facebook screens (JUnit `FbForegroundStateTest`, 5 tests, in
  `app/src/testDebug/`). **US1's app_foreground must use the same rule.** The rest of this run's
  numbers are unaffected (they are measured at real entries/exits).
- `S7-SM-A725F-20261208-183058.log`: **the valid S7 run**, 18:30:58 to 18:41:08 (10.2 min),
  `END reason=user_stop`, no ERR, no empty answers. 603 requestCellInfoUpdate calls, one every
  1.007 s (p50), answered in 27 ms (p50, max 125 ms). **The modem refreshes serving-cell values
  about every 2 s**: the cell timestamp changes on 50% of the 1 s requests, values on 48%, median
  interval between value changes 2.02 s (max 6.1 s). Returned data is about 1 s old (age p50
  0.95 s, max 1.97 s). The passive CellInfoListener fires at the same 2 s rhythm (0.50 per
  request). Changing fields: rsrp, rsrq, ta, rssnr. Identical numbers in minutes 0-5 and 5-10;
  the serving cell (PCI 480, EARFCN 1850) never changed, so no handover happened (the tester
  confirmed minutes 5-10 were Facebook in front while walking outdoors; S7 itself logs no Facebook
  events). Meaning for the plan: at 1 s rows, each radio value repeats for about 2 rows;
  requesting every 1 s is still worth it (cheap, 27 ms) because it catches each 2 s refresh
  within about 1 s.
- Fixed during these runs: spike-capture.ps1 never started the capture (pkill matched its own
  shell, and the background job died with the adb session); S6 stop crashed with 0 Facebook lines;
  a stale 20-min auto-stop timer from an earlier run reset the hub to "Idle" and disabled STOP
  while a later run kept going (timer now cancelled and scoped to its own run, STOP always
  enabled); periodic probe ticks are now wrapped so an exception logs `ERR` instead of silently
  stopping the 1 s loop.

**Second phone (2026-12-08):** Samsung Galaxy S24 Ultra (SM-S928B), Android 17 (SDK 37), build
CP2A.260605.016.S928BXXU6EZJB, serial RFCXA1CEEDW, dual SIM (slot 1 in use, slot 2 absent), 5G
capable (display override NR_NSA seen over LTE carriers [20000, 20000, 10000]). Debug build
installed. Facebook `com.facebook.katana` is NOT installed in the main user (only Messenger and
Facebook system stubs); a Secure Folder (user 150) exists and is not accessible to adb. s2cap.sh,
`logcat -b events`, setsid/nohup/pkill/awk all work on it. dumpsys telephony.registry on Android
17 no longer prints mDataConnectionNetworkType (the app logs dnt itself).

**S1 on the S24 (2026-12-08):** `evidence/S1-SM-S928B-20261208-192927.log`, 10 min, valid, NR_NSA
throughout; recorded in S1-summary.md and research.md. Two findings that contradict current
rules, proposed to the user, NOT yet applied: (1) in NSA the NR values exist only in
SignalStrength's CellSignalStrengthNr, never in CellInfo, so plan/T052/dictionary rows 34-36 must
allow that source for nr_rsrp/nr_rsrq/nr_sinr (nr_pci/nr_frequency stay DDNR); (2)
getCellBandwidths() returned [20000,0], so FR-011 counting must ignore entries <= 0. The run was
outdoors (tester). Indoor S24 run `S1-SM-S928B-20261208-195104.log` (19:51:04 to 20:01:05) also
valid: NR_NSA throughout, NR values via SignalStrength in 586 of 589 ticks, bandwidths
[20000,20000,10000] in every tick, one serving cell.

**T028 done (2026-12-08):** `evidence/S1-, S2-, S3-, S6-, S7-summary.md` written; research.md
has Results for S1, S2, S3, S6, S7 (S4, S5 still pending) and notes on D1, D4, D7; plan.md changed
in two places where the evidence contradicted it: LTE/NR signal values and `signal_level` come from
the registered cell of `requestCellInfoUpdate()`/CellInfoListener, not `SignalStrength` (S1), and
the per-activity Facebook foreground rule with 500 ms polling (S6); plus a note that radio values
repeat about every 2 rows (S7) and lat/lon is the latest fix (S3). tasks.md T028 marked [X].
Follow-ups (user approved, done): data-dictionary row 23 `signal_level` now from the registered
cell's CellInfo; T052 no longer lists a SignalStrengths listener. Still open: S1 needs a second
phone (other maker) and a 5G phone for nr_*.

**Previously – tester runs the spikes** following `tools/spike/README.md` (S1 ×2, S2, S3, S6, S7), then
`pull-spike-logs.ps1`. Then T028: Claude writes `evidence/S*-summary.md` and the `research.md`
results only from those files, and adjusts `plan.md` only where the evidence contradicts it.

**Then:** 8c (update research, spikes S4 VPN and S5 accessibility), 8d (US1 + US2), 8e (US3–US6,
field validation, `validation.md` with VERIFIED / PARTIAL / UNVERIFIED per field).

To resume in a new chat: open this folder in Claude Code, point it to this file and to
`specs/001-fb-radio-telemetry/tasks.md`, and say "spike logs are in evidence/, do T028"
(or "continue with implement phase 8b" if the spikes have not been run yet).
