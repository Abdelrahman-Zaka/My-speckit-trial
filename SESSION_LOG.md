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
| `specs/001-fb-radio-telemetry/tasks.md` | 102 tasks, T001–T022 marked done |
| `specs/001-fb-radio-telemetry/checklists/` | requirements.md (16/16), data-integrity.md (30/30) |

---

## 8. Where things stand and what comes next

**Done:** Setup, Spec Kit steps 1–7, analyze fixes, implement phase 8a (T001–T022).

**Next – implement phase 8b (spikes S1, S2, S3, S6, S7; tasks T023–T028):**
Claude builds debug-only tools and gives exact phone steps; the tester runs them and pastes real
logs; only then are results written to `research.md`. Needed from the user:
1. A physical, non-rooted Android 12+ phone with a SIM (ideally two from different makers).
2. Developer options + USB debugging on, connected by USB.
3. Official Facebook installed and logged in to a test account.
4. `adb devices` shows the phone as `device`.

**Then:** 8c (update research, spikes S4 VPN and S5 accessibility), 8d (US1 + US2), 8e (US3–US6,
field validation, `validation.md` with VERIFIED / PARTIAL / UNVERIFIED per field).

To resume in a new chat: open this folder in Claude Code, point it to this file and to
`specs/001-fb-radio-telemetry/tasks.md`, and say "continue with implement phase 8b".
