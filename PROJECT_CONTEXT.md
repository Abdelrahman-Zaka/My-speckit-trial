# FbRadioProbe: Full Project Context (A to Z)

**Snapshot date:** 2026-12-08 · **Branch:** `001-fb-radio-telemetry` · **Latest commit:** `6dc178d`
(in sync with `origin`) · **Build check run while writing this file:** `testDebugUnitTest assembleDebug`
→ BUILD OK, **34 tests, 0 failures** (8 suites).

This file pulls together everything recorded in the chat sessions (2026-12-06 to 2026-12-08) and the
repository: the session log, the constitution, spec, plan, research, data model, contracts, tasks,
spike evidence summaries and git history. It is meant for a presentation and for AI agents that
need the full picture.

> **For AI agents: rules for using this file**
> - The source of truth is still the repository. Priority when sources disagree:
>   `.specify/memory/constitution.md` > `specs/001-fb-radio-telemetry/spec.md` >
>   `contracts/data-dictionary.md` > `plan.md` > `tasks.md` > `SESSION_LOG.md` > this file.
> - The project's working rules are in `CLAUDE.md` and `SESSION_LOG.md` §0. Ask the project owner
>   before changing spec rules, committing or pushing. Never invent evidence.
> - The diagrams use Mermaid (they render on GitHub and in VS Code with a Mermaid extension).
>   Status colours: **green = done and verified**, **amber = partial**, **grey = not started**.

---

## Table of contents

1. [What the project is](#1-what-the-project-is)
2. [Architecture](#2-architecture)
3. [The data model: 44 fields and the NULL + reason rule](#3-the-data-model-44-fields-and-the-null--reason-rule)
4. [Key rules as decision diagrams](#4-key-rules-as-decision-diagrams)
5. [Process followed (Spec Kit) and timeline](#5-process-followed-spec-kit-and-timeline)
6. [Research spikes: method and measured results](#6-research-spikes-method-and-measured-results)
7. [All problems encountered](#7-all-problems-encountered)
8. [Completely finished (verified)](#8-completely-finished-verified)
9. [Partially finished](#9-partially-finished)
10. [Not started](#10-not-started)
11. [Complete plan for the coming days](#11-complete-plan-for-the-coming-days)
12. [Pros and cons of the application](#12-pros-and-cons-of-the-application)
13. [Open decisions waiting for the project owner](#13-open-decisions-waiting-for-the-project-owner)
14. [Environment, build and how to resume](#14-environment-build-and-how-to-resume)
15. [File map and glossary](#15-file-map-and-glossary)

---

## 1. What the project is

**FbRadioProbe** is a Java Android app (minSdk 31 = Android 12+) for field measurements on a
**normal, non-rooted phone**. While a tester uses the official Facebook app (especially Reels), it
records one time-stamped row per second that combines:

- **location** (lat/lon),
- **cellular radio quality** (LTE RSRP/RSRQ/SINR/RSSI/TA, cell identity, band, frequency, 5G NR
  values, reported carrier aggregation),
- an **estimate of Facebook's downlink data rate** (not the player bitrate),
- **context** (Facebook in foreground or not, battery, device, OS, session).

It **never modifies, hooks or automates Facebook** and reads no Facebook content.

**Why:** researchers want to relate Facebook video experience to radio conditions on phones real
users own, without root, and with an honest record of what could *not* be measured and why.

**Users:** the *field tester* (starts/stops sessions, uses Facebook normally) and the *analyst*
(opens the exported CSV and data-availability report on a PC).

**Core idea that shapes everything:** of the 44 requested fields, 7 live inside Facebook's video
player and are **not collectable** without root. They still exist as columns, always NULL with the
reason `NOT_COLLECTABLE_NON_ROOT`. Every other missing value is also NULL with exactly one reason
code. Nothing is ever faked or defaulted to 0.

**Origin:** the requirements come from `SpecKit_Facebook_Telemetry_Android_Guide.md` (guide dated
2026-12-03). The guide merged 52 requested names (a diagram plus three lists) into 44 unique fields
(8 duplicates merged) and prescribed the Spec Kit workflow used here.

---

## 2. Architecture

### 2.1 Architectural style

| Aspect | Choice | Reason |
|---|---|---|
| Process | Spec-driven development with GitHub Spec Kit: constitution → specify → clarify → plan → checklist → tasks → analyze → implement, one git commit per step | Guide requirement; every rule is written before code |
| Evidence-first | Device behaviour is measured in **research spikes S1–S7** on real phones *before* the code that depends on it | Android radio APIs differ per phone and network; assumptions were wrong in several places (see §6) |
| App structure | Single Gradle module `app`; **pure-Java core** (no Android imports) + thin **Android adapter** layer | The core runs under plain JUnit; adapters wrap platform APIs and produce snapshots |
| Runtime pattern | Callbacks update thread-safe **snapshots**; a single-thread **sampler** ticks every 1 s (plus event ticks); a pure **RowAssembler** turns snapshots into a row; rows are batch-written to Room | Deterministic, testable, low overhead |
| Hosting | Foreground service of type `location`, started only from the visible activity | Android forbids starting a location FGS from the background; S3 proved no background-location permission is needed |
| Storage | Room (SQLite), local only; export via Storage Access Framework | Privacy (data stays on the phone) |
| Debug tooling isolation | All spike tools live in the **`debug` source set** (`app/src/debug/...`); never in release | Release APK stays clean |
| Language / build | Java 17 language level, AndroidX, ViewBinding, Material, Room (annotationProcessor), Play services Location, JUnit 4; AGP 9.5.3, Gradle 9.8.1, compile/target SDK 37 | Constitution VIII (no Kotlin) and the installed toolchain |

### 2.2 System context

```mermaid
flowchart LR
    subgraph Phone["Tester's phone (non-rooted, Android 12+, SIM)"]
        FB["Official Facebook app<br/>com.facebook.katana / .lite<br/>(never modified)"]
        subgraph APP["FbRadioProbe"]
            CORE["Collection + Room DB"]
            VPN["Local VpnService<br/>(Facebook traffic only, planned)"]
        end
        OS["Android public APIs<br/>Telephony, Location, UsageStats,<br/>ConnectivityManager, BatteryManager"]
    end
    NET["Mobile network<br/>LTE / 5G NSA"]
    CDN["Facebook servers / CDN"]
    PC["Analyst PC<br/>CSV + availability report"]

    OS -->|radio, location, foreground events| CORE
    FB -->|packets, planned tier2| VPN
    VPN -->|forwarded, protected sockets| CDN
    VPN -->|byte counts + host names only| CORE
    FB -.->|normal traffic without VPN| CDN
    NET --- OS
    CORE -->|user-chosen SAF export| PC
```

### 2.3 Runtime architecture (target design from `plan.md`)

```mermaid
flowchart TB
    subgraph UI["ui/ (Android)"]
        MA["MainActivity<br/>Start / Stop"]
        CF["ConsentFlowActivity"]
        LA["LiveActivity"]
        EA["ExportActivity"]
        SA["SettingsActivity"]
        SL["SessionListActivity"]
    end

    subgraph SVC["service/ (Android)"]
        CS["CollectionService<br/>FGS type=location"]
        SM["SessionManager"]
    end

    subgraph SRC["collect/ sources (Android adapters)"]
        TS["TelephonySource<br/>CellInfo + requestCellInfoUpdate,<br/>ServiceState, DisplayInfo"]
        LS["LocationSource<br/>Fused / LocationManager"]
        NS["NetworkSource<br/>ConnectivityManager"]
        FD["ForegroundDetector<br/>UsageStats, 500 ms poll"]
        DB_["DeviceBatteryMapper"]
        T3["Tier3CounterSource<br/>TrafficStats"]
        PV["ProbeVpnService + Forwarder<br/>SNI / DNS parsers"]
    end

    subgraph SNAP["Thread-safe snapshots"]
        RS["RadioSnapshot"]
        NSn["NetworkSnapshot"]
        FS["FlowStats"]
    end

    subgraph CORE["Pure-Java core (JUnit-testable)"]
        SMP["Sampler<br/>1 s tick + event ticks"]
        RA["RowAssembler"]
        MAP["LteMapper / NrMapper /<br/>TimeLocationMapper"]
        SEN["SentinelMapper"]
        CH["ChannelConverter<br/>EARFCN / NRARFCN to MHz, band"]
        CA["CaClassifier"]
        RE["RateEstimator"]
        WT["WatchTimeTracker"]
        CD["CellDistance"]
        RB["RowBuilder<br/>enforces NULL + reason"]
    end

    subgraph DATA["data/ (Room)"]
        ROOM[("AppDatabase<br/>session, measurement_row")]
    end

    subgraph EXP["export/"]
        CSV["CsvWriter"]
        AR["AvailabilityReport"]
        JM["JsonMini"]
    end

    MA --> CS
    CS --> SM
    CS --> SMP
    TS --> RS
    LS --> RS
    NS --> NSn
    PV --> FS
    T3 --> FS
    FD --> SMP
    SMP --> RA
    RS --> RA
    NSn --> RA
    FS --> RE
    RA --> MAP --> SEN
    MAP --> CH
    RA --> CA
    RA --> RE
    RA --> WT
    RA --> CD
    RA --> RB
    RB -->|batched every 10 rows or 10 s| ROOM
    ROOM --> LA
    ROOM --> EA --> CSV
    EA --> AR
    RB --> JM
```

### 2.4 Package map with build status

```mermaid
flowchart LR
    classDef done fill:#c8e6c9,stroke:#2e7d32,color:#000
    classDef partial fill:#ffe0b2,stroke:#ef6c00,color:#000
    classDef todo fill:#e0e0e0,stroke:#616161,color:#000

    DATA["data/<br/>enums, DataDictionary,<br/>SessionEntity, MeasurementRow,<br/>DAOs, AppDatabase"]:::done
    RADIO["radio/<br/>SentinelMapper, ChannelConverter,<br/>CellDistance; CaClassifier missing"]:::partial
    COLLECT["collect/<br/>NullableValue, RowBuilder;<br/>sources, mappers, Sampler,<br/>RowAssembler missing"]:::partial
    EXPORT["export/<br/>JsonMini; CsvWriter,<br/>AvailabilityReport missing"]:::partial
    RATE["rate/ and rate/vpn/<br/>placeholder only"]:::todo
    WATCH["watch/<br/>placeholder only"]:::todo
    SERVICE["service/<br/>placeholder only"]:::todo
    UI["ui/ + MainActivity<br/>empty skeleton screen"]:::todo
    SPIKE["debug spike/ tools<br/>S1, S2, S3, S6, S7 done; S4, S5 missing"]:::partial
```

### 2.5 Spike (research) tooling architecture (built and used)

```mermaid
flowchart LR
    subgraph PHONE["Test phone (debug build)"]
        HUB["SpikeHubActivity<br/>launcher 'FbRP Spikes'"]
        FGS["S3ProbeService<br/>location FGS, hosts one probe,<br/>auto-stop after 20 min"]
        P1["S1RadioDump"]
        P2["S2BandwidthLogger"]
        P3["S3LocationCellProbe"]
        P6["S6ForegroundProbe<br/>+ FbForegroundTracker"]
        P7["S7CellInfoRate"]
        LOG["SpikeLog<br/>files/spike/*.log + logcat FbRadioProbe-S*"]
        CAP["s2cap.sh (dumpsys telephony.registry ~1/s)<br/>or logcat -b events (S6)"]
    end
    subgraph PCX["Windows PC"]
        SC["spike-capture.ps1<br/>start / stop reference capture"]
        PULL["pull-spike-logs.ps1<br/>run-as copy"]
        EVD["specs/.../evidence/<br/>logs + S*-summary.md"]
    end
    HUB --> FGS
    FGS --> P1 & P2 & P3 & P6 & P7
    P1 & P2 & P3 & P6 & P7 --> LOG
    SC -->|adb shell, setsid nohup| CAP
    LOG -->|adb| PULL --> EVD
    CAP -->|adb pull| EVD
```

Log line format: `wall_ms elapsed_ms KIND key=value...`; `2147483647` means UNAVAILABLE. Shared
helpers: `RadioFormat` (public getters only), `DisplayTracker`, `Probe`.

---

## 3. The data model: 44 fields and the NULL + reason rule

### 3.1 Field classes

| Class | Count | Meaning |
|---|---|---|
| DIRECT | 11 | A public API returns the value reliably (given permissions) |
| GENERATED | 5 | Created by the app: `session_id`, `sync_state`, `ca_source`, `bitrate_source`, `bitrate_confidence` |
| DEVICE-DEPENDENT | 16 | A public API exists, but many phones/networks return nothing |
| DERIVED OR ESTIMATED | 5 | `watch_duration_s`, `cdn_host`, `estimated_bitrate_kbps`, `est_cell_distance`, `ca_flag` |
| NOT COLLECTABLE | 7 | `reel_number`, `reel_duration`, `current_quality_label`, `buffer_health_s`, `max_resolution`, `reel_url`, `playing_bitrate_kbps` |

```mermaid
pie title 44 dictionary fields by availability class
    "DIRECT" : 11
    "GENERATED" : 5
    "DEVICE-DEPENDENT" : 16
    "DERIVED OR ESTIMATED" : 5
    "NOT COLLECTABLE" : 7
```

### 3.2 All 44 fields (dictionary order = CSV column order)

| # | Field | Class | Source (public SDK) |
|---|---|---|---|
| 1 | timestamp | DIRECT | `System.currentTimeMillis()` |
| 2 | segment_start_timestamp | DIRECT | app clock at watch-segment start |
| 3–4 | lat, lon | DIRECT | FusedLocationProviderClient / LocationManager |
| 5, 6 | reel_number, reel_duration | NOT COLLECTABLE | none |
| 7 | watch_duration_s | DERIVED | UsageStats foreground time (+ optional accessibility) |
| 8–11 | current_quality_label, buffer_health_s, max_resolution, reel_url | NOT COLLECTABLE | none |
| 12 | cdn_host | DERIVED | VpnService: TLS SNI / DNS answer (host name only) |
| 13 | playing_bitrate_kbps | NOT COLLECTABLE | none |
| 14 | estimated_bitrate_kbps | DERIVED | tier2 VPN per-flow bytes; tier3 TrafficStats deltas |
| 15, 16 | bitrate_source, bitrate_confidence | GENERATED | app rules |
| 17 | operator | DIRECT | `getNetworkOperatorName()` / `getNetworkOperator()` |
| 18 | network_type | DIRECT | `getDataNetworkType()` + `TelephonyDisplayInfo` |
| 19–22 | rsrp, rsrq, sinr, cqi | DEVICE-DEP. | `CellSignalStrengthLte` of the registered cell |
| 23 | signal_level | DIRECT | `getLevel()` of the registered cell's CellInfo |
| 24 | timing_advance | DEVICE-DEP. | `CellSignalStrengthLte.getTimingAdvance()` |
| 25 | est_cell_distance | DERIVED | TA × 78.12 m |
| 26 | rssi | DEVICE-DEP. | `CellSignalStrengthLte.getRssi()` |
| 27–30 | cell_id, pci, band, frequency | DEVICE-DEP. | `CellIdentityLte` (EARFCN → MHz via TS 36.101) |
| 31 | ca_flag | DERIVED | `ServiceState.getCellBandwidths()` length |
| 32 | ca_source | GENERATED | app rule |
| 33 | cell_bandwidths | DEVICE-DEP. | `ServiceState.getCellBandwidths()` |
| 34–36 | nr_rsrp, nr_rsrq, nr_sinr | DEVICE-DEP. | `CellSignalStrengthNr` (source under discussion for 5G NSA, §13) |
| 37–38 | nr_pci, nr_frequency | DEVICE-DEP. | `CellIdentityNr` (NRARFCN → MHz via TS 38.104) |
| 39 | app_foreground | DIRECT | UsageStatsManager events |
| 40 | session_id | GENERATED | `UUID.randomUUID()` |
| 41–43 | device_model, os_version, battery_pct | DIRECT | `Build`, `BatteryManager` |
| 44 | sync_state | GENERATED | PENDING → EXPORTED |

**Supporting columns 45–50:** `transport` (CELLULAR/WIFI/NONE), `null_reasons` (flat JSON
`{"field":"REASON"}`), `watch_duration_basis`, `schema_version` (1), `earfcn`, `nrarfcn` (raw
channels, kept so MHz can be re-derived). CSV = **50 columns**; Room `measurement_row` = 51
columns (`row_id` + 50). Table `session` has 8 columns.

### 3.3 The 7 NULL reason codes (constitution v1.1.0)

| Code | Abbrev. | Meaning |
|---|---|---|
| `NOT_COLLECTABLE_NON_ROOT` | NCR | Field cannot be collected on a non-rooted phone (always for the 7 fields) |
| `PERMISSION_DENIED` | PD | Required permission/access not granted |
| `PERMISSION_LIMITED` | PL | Only partial permission (e.g. coarse location → no cell identity) |
| `DEVICE_DID_NOT_REPORT` | DDNR | API exists, phone returned UNAVAILABLE/empty |
| `NOT_APPLICABLE_RAT` | NAR | Wrong radio technology (e.g. NR fields with no NR cell) |
| `NO_SERVICE` | NS | No SIM / airplane mode / no service |
| `NOT_APPLICABLE_STATE` | NAS | Precondition not met (e.g. no rate estimate while Facebook is in background). **Added on 2026-12-06** (v1.0.0 → v1.1.0) |

### 3.4 Validation rules (data-model.md)

- **V1** every NULL dictionary column has exactly one reason in `null_reasons`.
- **V2** the 7 NOT COLLECTABLE columns are always NULL + NCR.
- **V3** no stored value equals a sentinel (`Integer.MAX_VALUE`, `UNAVAILABLE`, `UNAVAILABLE_LONG`, negative channel).
- **V4** `ca_flag` TRUE ⇒ source SERVICE_STATE_BANDWIDTHS and ≥ 2 bandwidths; FALSE ⇒ exactly 1; NULL ⇒ source NONE or DISPLAY_INFO_INDICATOR.
- **V5** Facebook not in front ⇒ `bitrate_source` NONE and no estimate.
- **V6** Wi-Fi ⇒ source TIER3 or NONE, confidence never HIGH.
- **V7** source NONE ⇒ estimate and confidence NULL (NAS / PD / DDNR).
- **V8** `cdn_host` is a bare host name (no scheme, path, port, query).
- **V9** `est_cell_distance` NULL ⇔ `timing_advance` NULL.

### 3.5 Entity and state diagram

```mermaid
erDiagram
    SESSION ||--o{ MEASUREMENT_ROW : contains
    SESSION {
        string session_id PK "UUID v4"
        long started_at "UTC ms"
        Long ended_at "NULL while running"
        string end_reason "USER_STOP, FACEBOOK_BACKGROUND_30_MIN, PROCESS_DIED"
        int sampling_interval_ms "default 1000"
        string device_model
        string os_version
        int schema_version "1"
    }
    MEASUREMENT_ROW {
        long row_id PK
        string session_id FK
        long timestamp "index with session_id"
        various dictionary_fields "44 columns, boxed nullable"
        string null_reasons "flat JSON"
        string sync_state "PENDING or EXPORTED"
        int earfcn
        int nrarfcn
    }
```

```mermaid
stateDiagram-v2
    [*] --> RUNNING: tester taps Start
    RUNNING --> ENDED_USER_STOP: tester taps Stop
    RUNNING --> ENDED_FB_BG_30MIN: Facebook in background 30 min
    RUNNING --> ENDED_PROCESS_DIED: found RUNNING at next app start
    note right of ENDED_PROCESS_DIED: closed at the last row's timestamp

    state "Row sync_state" as SYNC {
        PENDING --> EXPORTED: SAF export succeeded
        PENDING --> PENDING: export failed
    }
```

---

## 4. Key rules as decision diagrams

### 4.1 Carrier aggregation (FR-011 to FR-013, constitution IV)

CA can only be "**reported**" (the modem lists several serving cells); it can never be called
"active". The only public source is `ServiceState.getCellBandwidths()`.

```mermaid
flowchart TD
    A["Read ServiceState.getCellBandwidths()"] --> B{"ServiceState present<br/>and array non-empty?"}
    B -- no --> C{"Display override is<br/>LTE_CA or LTE_ADVANCED_PRO?"}
    C -- yes --> D["ca_flag = NULL<br/>ca_source = DISPLAY_INFO_INDICATOR"]
    C -- no --> E["ca_flag = NULL<br/>ca_source = NONE<br/>reason DDNR, or NS without service"]
    B -- yes --> P["PROPOSED, not applied:<br/>drop entries of 0 or less"]
    P --> F{"How many entries?"}
    F -- "2 or more" --> G["ca_flag = TRUE (reported)<br/>ca_source = SERVICE_STATE_BANDWIDTHS"]
    F -- "exactly 1" --> H["ca_flag = FALSE<br/>ca_source = SERVICE_STATE_BANDWIDTHS"]
    style P fill:#ffe0b2,stroke:#ef6c00
```

Never used (forbidden or non-public): `PhysicalChannelConfigListener` (needs
`READ_PRECISE_PHONE_STATE`), hidden `isUsingCarrierAggregation()`, parsing `ServiceState.toString()`.

### 4.2 Video data-rate estimate (FR-014, FR-015a–c)

```mermaid
flowchart TD
    S["Each row"] --> U{"Usage access granted?"}
    U -- no --> N1["source = none, estimate NULL (PD)"]
    U -- yes --> F{"Facebook in foreground?"}
    F -- no --> N2["source = none, estimate NULL (NAS)"]
    F -- yes --> W{"Transport = Wi-Fi?"}
    W -- yes --> T3W["tier3, confidence LOW"]
    W -- no --> V{"VPN running and<br/>Facebook flows seen?"}
    V -- yes --> T2["tier2: per-flow downlink bytes,<br/>5 s smoothing"]
    V -- no --> T3["tier3: device-wide TrafficStats delta,<br/>confidence LOW"]
    T2 --> H{"Steady window (CV of last 5 values at most 0.5, provisional)<br/>AND video host matched?"}
    H -- yes --> HI["confidence HIGH"]
    H -- no --> LO["confidence LOW"]
    NOTE["tier1 (player bitrate) is reserved, never emitted.<br/>Video-host list is EMPTY until spike S4, so HIGH is impossible until then."]
```

### 4.3 Facebook foreground detection (learned from spike S6)

Rule: Facebook is in front while the **Facebook activity that resumed last** has not paused or
stopped. PAUSED/STOPPED of an *older* Facebook activity is ignored, because it can arrive after
the new screen's RESUMED. Any other package's RESUMED means Facebook left. Poll every 500 ms.

```mermaid
stateDiagram-v2
    [*] --> NOT_IN_FRONT
    NOT_IN_FRONT --> IN_FRONT: Facebook activity X RESUMED (remember X)
    IN_FRONT --> IN_FRONT: Facebook activity Y RESUMED (remember Y)
    IN_FRONT --> IN_FRONT: PAUSED or STOPPED of an older activity, not the remembered one (ignored)
    IN_FRONT --> NOT_IN_FRONT: remembered activity PAUSED or STOPPED
    IN_FRONT --> NOT_IN_FRONT: another package RESUMED
```

### 4.4 Choosing a NULL reason for a radio field

```mermaid
flowchart TD
    A["Radio field value needed"] --> P{"READ_PHONE_STATE and<br/>location granted?"}
    P -- "denied" --> PD["NULL + PERMISSION_DENIED"]
    P -- "coarse only (cell identity)" --> PL["NULL + PERMISSION_LIMITED"]
    P -- granted --> S{"In service?"}
    S -- no --> NS["NULL + NO_SERVICE"]
    S -- yes --> R{"Field's RAT present?<br/>e.g. NR field and NR reported"}
    R -- no --> NAR["NULL + NOT_APPLICABLE_RAT"]
    R -- yes --> V{"Value is a sentinel<br/>MAX_VALUE, UNAVAILABLE, -1 channel, empty array?"}
    V -- yes --> DD["NULL + DEVICE_DID_NOT_REPORT"]
    V -- no --> OK["Store value"]
```

### 4.5 Where radio values come from (after the spikes)

```mermaid
flowchart LR
    subgraph API["Public Android APIs"]
        RCU["requestCellInfoUpdate() every tick<br/>+ CellInfoListener"]
        SS["SignalStrength<br/>getCellSignalStrengths()"]
        SST["ServiceState.getCellBandwidths()"]
        DI["TelephonyDisplayInfo override"]
    end
    RCU -->|"registered LTE cell"| LTE["rsrp, rsrq, sinr, cqi, rssi, TA,<br/>signal_level, cell_id, pci, band, earfcn"]
    RCU -->|"CellInfoNr, if listed (5G SA)"| NRID["nr_pci, nrarfcn, NR signal"]
    SS -.->|"PROPOSED for 5G NSA only:<br/>CellSignalStrengthNr"| NRSIG["nr_rsrp, nr_rsrq, nr_sinr"]
    SST --> CAF["cell_bandwidths, ca_flag"]
    DI --> CAS["ca_source = DISPLAY_INFO_INDICATOR,<br/>network_type detail"]
    WARN["SignalStrength is NOT used for LTE values:<br/>up to 59 s stale on the A72"]
```

---

## 5. Process followed (Spec Kit) and timeline

```mermaid
flowchart LR
    classDef done fill:#c8e6c9,stroke:#2e7d32,color:#000
    classDef partial fill:#ffe0b2,stroke:#ef6c00,color:#000
    classDef todo fill:#e0e0e0,stroke:#616161,color:#000
    S0["Phase 0<br/>setup"]:::done --> S1["1 Constitution<br/>v1.1.0"]:::done --> S2["2 Specify<br/>44 fields"]:::done --> S3["3 Clarify<br/>7 answers"]:::done --> S4["4 Plan"]:::done --> S5["5 Checklist<br/>30/30"]:::done --> S6["6 Tasks<br/>102"]:::done --> S7["7 Analyze<br/>fixes applied"]:::done --> I8a["8a Foundations<br/>T001-T022"]:::done --> I8b["8b Spikes S1 S2 S3 S6 S7<br/>T023-T028"]:::done --> I8c["8c Spikes S4 S5<br/>T029-T032"]:::todo --> I8d["8d US1 + US2<br/>MVP"]:::todo --> I8e["8e US3-US6,<br/>validation, polish"]:::todo
```

### 5.1 Timeline (from git history and the session log)

| Date | Work | Commit(s) |
|---|---|---|
| 2026-12-06 | Android skeleton written by hand (package `com.example.fbradioprobe`, minSdk 31, Java 17) | `8959809` |
| 2026-12-06 | Spec Kit 1.4.2 scaffolding (`specify init ... --ignore-agent-tools --integration claude --script ps`) | `9b184b4` |
| 2026-12-06 | Constitution v1.0.0 (9 principles) | `71eccf5` |
| 2026-12-06 | Spec with 44-field dictionary; requirements checklist 16/16 | `898cb8a` |
| 2026-12-06 | Clarifications (7 topics) | `b20e3fa` |
| 2026-12-06 | Plan, research, data model, contracts, quickstart | `376b60a` |
| 2026-12-06 | Data-integrity checklist (30 items), then 8 requirement gaps fixed | `c22fe96`, `4f5e787` |
| 2026-12-06 | Constitution v1.1.0: add `NOT_APPLICABLE_STATE` | `c9d23af` |
| 2026-12-06 | Tasks (100), then analyze remediation C1–C5, I1, U1 → 102 tasks | `a5e746c`, `7f6796e` |
| 2026-12-06/07 | Build pinned to the installed Android Studio toolchain; phase 8a code + 29 JUnit tests | `417830d`, `24f6bee` |
| 2026-12-07 | Session log for recovery; spike tooling T023–T027 | `1f417b5`, `3b4f936` |
| 2026-12-08 | Tester runs on Galaxy A72 (S1 ×2, S2 ×2, S3, S6 ×2, S7); T028 results | `3f464f4` |
| 2026-12-08 | S1 ×2 on Galaxy S24 Ultra (5G NSA) | `8675695` |
| 2026-12-08 | Session log as full handoff + `CLAUDE.md`; pushed to origin | `6dc178d` |

### 5.2 Decisions taken in the chats

| # | Question | Decision |
|---|---|---|
| 1 | Create the Android project in Android Studio or by hand? | Claude writes it by hand |
| 2 | Where does the project live? | This folder, no subfolder |
| 3 | Who runs `/speckit-*`? | Claude runs everything |
| 4 | No reason code for "precondition not met" | Add `NOT_APPLICABLE_STATE` (constitution v1.1.0) |
| 5 | Android SDK | Owner installed Android Studio 2026.2.2; Claude used its AGP, Gradle, SDK 37, JBR |
| 6 | Apply analyze fixes C1–C5, I1, U1 | Yes |
| 7 | Data-dictionary row 23 and T052 after S1 | Updated: `signal_level` and LTE values from the registered cell's CellInfo, no SignalStrengths listener |
| 8 | Phone and network for T029 (S4) | Galaxy S24 Ultra on 5G (automatic mode) |
| 9 | Build or reuse a packet forwarder | Write our own; NetGuard and PCAPdroid are GPL-3 (would force GPL); to be recorded in T030 |

### 5.3 Clarifications (Spec Kit step 3, all guide defaults accepted)

| Topic | Decision |
|---|---|
| timestamps | `timestamp` = UTC ms at sampling; `segment_start_timestamp` = UTC ms at watch-segment start (reset when Facebook returns to front or Reels screen changes, if detectable) |
| sync_state | PENDING default, EXPORTED after export; UPLOADED/FAILED reserved, never set in v1 |
| bitrate tiers | tier1 reserved/never; tier2 VPN per-flow; tier3 device-wide; none. HIGH only tier2 + steady + foreground + video host |
| sampling | 1 s periodic + extra row on cell change, network-type change, Facebook foreground change |
| LTE vs NR | generic fields = registered primary cell (LTE anchor in NSA); `nr_*` = NR cell when reported |
| session | starts on Start; ends on Stop or after 30 min of Facebook in background |
| Wi-Fi | rows continue, `transport` = WIFI, estimates tier3 at most with LOW confidence |

(Spec Kit's clarify limit is 5 questions; all 7 were recorded because the guide requires them.)

---

## 6. Research spikes: method and measured results

Each spike: Claude builds debug-only tooling → the tester runs it on a real phone → logs pulled
with adb → Claude checks them thoroughly (structure, END line, ERR lines, gaps, clock, ranges,
sentinels, cross-checks against a PC reference) → results written to `evidence/S*-summary.md` and
`research.md`. Evidence is never invented.

### 6.1 Test phones

| Phone | Android | Network | Notes |
|---|---|---|---|
| Samsung Galaxy A72 (SM-A725F) | 14 | LTE only (icon 4G+) | Dual SIM (slot 1 in use). Facebook 589.0.0.103.55 in user 0. Secure Folder = user 150 (always use `--user 0`) |
| Samsung Galaxy S24 Ultra (SM-S928B) | 17 (SDK 37) | 5G NSA (NR_NSA over LTE) | Facebook **not installed in the main user** (only system stubs). dumpsys on Android 17 no longer prints the data network type |

### 6.2 Spike overview

| Spike | Question | Status | Answer in one line |
|---|---|---|---|
| S1 | Which radio fields does each phone report? | Done on 2 Samsung phones (4 runs) | LTE values ~100 %; **CQI never**; RSSI capped at −51; in 5G NSA NR values only via SignalStrength, NR PCI/frequency never |
| S2 | How does `getCellBandwidths()` track CA? | Done (A72) | App equals system in 669/672 samples, but the array is **often empty while CA exists** and sometimes stale |
| S3 | Does a location FGS keep data flowing with Facebook in front? | Done (A72) | **Yes, without `ACCESS_BACKGROUND_LOCATION`**; fixes ~every 2 s |
| S4 | Can a local VPN forward all Facebook traffic and measure its rate? | **Not started (T029)** | – |
| S5 | Can accessibility detect a Reels screen without reading text? | **Not started (T031)** | – |
| S6 | How fast is Facebook foreground detection? | Done (A72) | ~0.3 s median, worst 0.6 s (1.7 s cold start); **per-activity rule required** |
| S7 | How often does cell info really refresh? | Done (A72) | Modem refreshes **~every 2 s**; `requestCellInfoUpdate()` answers in ~27 ms |

### 6.3 Key measured facts

| Topic | Result |
|---|---|
| LTE fields (both phones) | rsrp, rsrq, sinr (RSSNR), rssi, TA, cell id, pci, band, earfcn reported ~100 % when a serving cell is listed; **cqi 0 %**; `CellIdentityLte.getBandwidth()` 0 % |
| RSSI | −51 dBm (top of range) in 89 % of A72 outdoor ticks and 100 % on the S24 outdoors: capped, read as "−51 or stronger" |
| `getSignalStrength()` freshness | A72 median 4.9 s, worst **59 s** (and disagrees with CellInfo); S24 median 0.6–0.8 s, worst 11.5 s |
| 5G NSA (S24) | **No `CellInfoNr` in any of ~1,190 cell lists**; NR SS-RSRP/RSRQ/SINR only in `SignalStrength` (100 % outdoors, 99.5 % indoors); NR PCI and NR-ARFCN never |
| Bandwidth array (S24) | Outdoors `[20000,0]` in 34 % of ticks (an entry of 0), else empty; indoors `[20000,20000,10000]` in 100 % |
| CA (S2, A72) | 69 % of empty arrays had 2–3 serving carriers (up to ~7 min; ~18 min in the first attempt, until re-registration); 10 % of 3-entry arrays had fewer; display LTE_CA with 1 carrier in 118 samples |
| Location (S3) | Facebook in front: 280 fixes in 592 s (1 per 2.1 s), age avg 2.8 s, max 10.6 s, accuracy avg 21 m; locked screen: ages up to ~9 s |
| Foreground (S6) | Run 2 (20 visits): in 0.29 s median (worst 0.52), out 0.31 s (worst 0.56); no switch missed |
| Cell-info rate (S7) | 603/603 requests answered, 27 ms median, data ~1 s old; values change on 48 % of 1 s requests, median 2.02 s between changes |

### 6.4 What changed in the plan because of evidence

| Evidence | Change | Applied? |
|---|---|---|
| S1: `getSignalStrength()` stale and inconsistent | LTE signal values and `signal_level` come from the registered cell of `requestCellInfoUpdate()`/CellInfoListener; no SignalStrengths listener (plan.md, dictionary row 23, T052) | Yes |
| S6: false 9.3 s "not in front" | Per-activity foreground rule, 500 ms polling (plan.md; spike tracker fixed + 5 JUnit tests) | Yes |
| S7: 2 s modem refresh | Keep 1 s tick; note that values repeat in ~2 rows | Yes (note) |
| S3: lat/lon age | Row's lat/lon is the latest fix (1–3 s old typically) | Yes (note) |
| S3: no background location needed | `ACCESS_BACKGROUND_LOCATION` stays out | Yes (confirmed D7) |
| S2: CA rules | Confirmed as written; stickiness note for `CaClassifier` | No change needed |
| S1 on S24: NR only in SignalStrength in NSA | Allow `CellSignalStrengthNr` from SignalStrength for nr_rsrp/rsrq/sinr when no NR CellInfo | **Proposed, NOT applied** (§13) |
| S1 on S24: `[20000,0]` | FR-011 counts only entries > 0 | **Proposed, NOT applied** (§13) |

---

## 7. All problems encountered

### 7.1 Environment and setup

| # | Problem | Cause | Resolution |
|---|---|---|---|
| E1 | `specify init` failed: "claude not found" | Claude runs inside the VS Code extension; no `claude` executable on PATH | Re-run with `--ignore-agent-tools` |
| E2 | Spec Kit skills (`/speckit-*`) not available in the running session | Skills load only in a new session | Claude read each `SKILL.md` and followed it manually |
| E3 | No Android SDK / adb at first | Not installed | Owner installed Android Studio; Claude wrote spec steps 6–7 in the meantime |
| E4 | Toolchain version choice | Plan assumed compileSdk 36 / JDK 17–21 | Pinned to what Studio installed: AGP 9.5.3, Gradle 9.8.1, SDK 37, JBR (OpenJDK 25) as build JDK, Java 17 target |
| E5 | `installDebug`: "No connected devices" | USB debugging off / prompt not accepted | Enable USB debugging, accept the prompt |
| E6 | No git branch helper extension | Spec Kit git extension not installed | Branch and `.specify/feature.json` created by hand |
| E7 | PowerShell 5.1 has no `&&` | Old PowerShell | Use `;` or `if ($?) {...}` |
| E8 | Git Bash rewrites `/data/local/tmp/...` for adb | MSYS path conversion | Prefix with `MSYS_NO_PATHCONV=1` or use PowerShell |

### 7.2 Tool bugs found during tester runs (all fixed)

| # | Problem | Fix |
|---|---|---|
| T1 | `spike-capture.ps1` never started the PC reference capture | `pkill -f` matched its own adb shell; background job died with the adb session. Now pkill runs in its own adb call with a `[x]yz` pattern, and jobs start with `setsid nohup ... < /dev/null &` |
| T2 | S6 stop crashed when there were 0 Facebook lines | Handled the empty case |
| T3 | A stale 20-min auto-stop timer from an earlier run reset the hub to "Idle" and greyed out STOP while a later run continued | Timer cancelled and scoped to its own run; STOP always enabled |
| T4 | An exception in a periodic probe tick could silently stop the 1 s loop | Ticks wrapped; exceptions logged as `ERR` lines |
| T5 | S6 reference capture of run 1 was overwritten by run 2 | Capture files now carry a timestamp (run 1 numbers kept in the summary) |
| T6 | **Foreground tracker bug:** Facebook reported "not in front" for 9.3 s while it was | Per-activity rule (§4.3), `FbForegroundStateTest` (5 tests). The production `ForegroundDetector` must use the same rule |

### 7.3 Data and measurement problems

| # | Problem | Status |
|---|---|---|
| D1 | S1 indoor run (A72): first 154 ticks returned an **empty cell list** | Cause unknown (possibly Location switched off at start, not confirmed); 73 % indoors = 100 % after 09:25:11 |
| D2 | CQI never reported on either phone | Accepted: `cqi` = NULL + DDNR on these phones |
| D3 | RSSI capped at −51 dBm | Accepted: store as reported, document as "−51 or stronger" |
| D4 | `getSignalStrength()` up to 59 s stale and disagreeing with CellInfo | Plan changed (§6.4) |
| D5 | `getCellBandwidths()` empty while 2–3 carriers served; sometimes stale | Rule confirmed: empty = NULL (unknown), TRUE = "reported", never "active" |
| D6 | Display override LTE_CA unreliable and flapping (45 callbacks in 12 min) | Stays "indicator only" |
| D7 | 5G NSA: no NR cell in CellInfo; NR values only via SignalStrength | Rule change proposed, waiting for owner |
| D8 | `[20000,0]` bandwidth array (entry of 0 kHz) | Rule change proposed, waiting for owner |
| D9 | NR leg dropped briefly 3 times while display still showed NR_NSA | nr_* must be NULL in those ticks; display alone proves nothing |
| D10 | S2 first attempt invalid (airplane mode at ~19 min instead of 10; PC capture did not run) | Re-run; first attempt kept only as an observation of stickiness |
| D11 | S1 outdoor run A had no `END` line (cut by a debug reinstall) | All flushed lines valid; used |
| D12 | S3: first 15 event lines came from before the run (query looks back in time) | Ignore EV lines older than the HEADER time |
| D13 | S6 run 1: only 10 switches (20 asked); only `LoginActivity` seen | Run 2 done properly (21 visits, Reels activities seen) |
| D14 | Claude's own early count treated `rssnr = -1` as missing | Corrected: −1 dB is a real value; serving-cell RSSNR present in 100 % |
| D15 | Pulled logs have CRLF line endings | Harmless |
| D16 | S3 place (indoors/outdoors) not recorded | Stated as missing context in the summary |
| D17 | S24 has no Facebook in the main user | Must be resolved before S4 on the S24 (§11) |
| D18 | Only Samsung phones tested; 5G standalone never observed | Open |

### 7.4 Process and documentation issues

| # | Issue | Status |
|---|---|---|
| P1 | Constitution lacked a reason for "precondition not met" | Fixed: v1.1.0 |
| P2 | Checklist found 8 gaps (NSA bandwidth mixing, stickiness, permissions table, retention FR-028, ethics, derived-field confidence, host matching, SC-004/SC-008 quantified) | Fixed, 30/30 |
| P3 | Analyze: C1–C5 (HIGH/MEDIUM), I1, U1 (LOW) | Fixed; added T101 (dependency audit), T102 (privacy audit), SC-007 test |
| P4 | `tasks.md` line 89 ends with stray text `...may start.bvfnj h` | **Open**, waiting for owner's OK to remove |
| P5 | `plan.md` still says compileSdk "provisionally 36", build JDK "17 or 21", and that dictionary row 23 "still needs the same change" (it was already changed) | **Open**: stale wording, found while writing this file; not yet raised with the owner |
| P6 | LTE/NR band tables in `ChannelConverter` typed from 3GPP specs | Unit-tested against published points; **not yet verified on device** (T095) |

---

## 8. Completely finished (verified)

Each item below was checked against the repository or re-run on 2026-12-08.

| Item | Proof |
|---|---|
| Phase 0 setup: Android skeleton, Spec Kit scaffolding, branch `001-fb-radio-telemetry` | Commits `8959809`, `9b184b4` |
| Constitution v1.1.0 (9 principles, 7 reason codes, forbidden-permission list) | `.specify/memory/constitution.md` |
| Spec: 6 user stories, FR-001…FR-028, SC-001…SC-008, 44-field dictionary (11/5/16/5/7) | `spec.md`; `DataDictionaryTest` checks the counts |
| Clarifications (7) | `spec.md` §Clarifications |
| Plan, research (API verification, decisions D1–D7), data model, contracts, quickstart | `specs/001-fb-radio-telemetry/` |
| Checklists: requirements 16/16, data-integrity 30/30 | `checklists/` |
| Tasks: 102 tasks with dependencies; analyze remediation applied | `tasks.md` |
| **Tasks T001–T028 marked done (28 of 102)** | `tasks.md`: 28 `[X]`, 74 `[ ]` |
| Phase 8a code: enums (9), `DataDictionary`, `SessionEntity`, `MeasurementRow`, DAOs, `AppDatabase`, `NullableValue`, `RowBuilder` (V1/V2), `SentinelMapper`, `ChannelConverter`, `CellDistance`, `JsonMini`, `ManifestGuardTest` | `app/src/main/java/...` |
| **Unit tests: 34 passing, 0 failures** (ManifestGuard 1, RowBuilder 8, DataDictionary 4, JsonMini 4, CellDistance 2, ChannelConverter 6, SentinelMapper 4, FbForegroundState 5) | Re-run on 2026-12-08 |
| `assembleDebug` succeeds | Re-run on 2026-12-08 |
| Room schema exported: `session` 8 columns, `measurement_row` 51 columns | `app/schemas/.../1.json` |
| Release manifest has no forbidden permission | `ManifestGuardTest` |
| Spike tooling for S1, S2, S3, S6, S7 + PC scripts + tester runbook | `app/src/debug/.../spike/`, `tools/spike/` |
| Spikes S1, S2, S3, S6, S7 run, checked and written up (T028) | `evidence/*.log`, `evidence/S*-summary.md`, `research.md` |
| S1 on a 5G phone (S24 Ultra, outdoors + indoors) | `evidence/S1-SM-S928B-*.log` |
| Plan updated where evidence contradicted it (signal source, foreground rule, notes) | `plan.md`, dictionary row 23, T052 |
| Everything committed and pushed | Branch in sync with `origin/001-fb-radio-telemetry` |

---

## 9. Partially finished

| Item | Done | Missing |
|---|---|---|
| Phase 3 spikes (T023–T032) | S1, S2, S3, S6, S7 (T023–T028) | S4 VPN (T029), license review (T030), S5 accessibility (T031), recording S4/S5 (T032) |
| S1 coverage | 2 Samsung phones, LTE and 5G NSA, indoor + outdoor | A non-Samsung phone; 5G standalone |
| `research.md` | Results for S1, S2, S3, S6, S7; notes on D1, D4, D7 | S4, S5 results; D5 (rate) and D6 (watch time) still open |
| `radio/` package | `SentinelMapper`, `ChannelConverter`, `CellDistance` | `CaClassifier` (T055) |
| `collect/` package | `NullableValue`, `RowBuilder` | All sources, mappers, `Sampler`, `RowAssembler` |
| `export/` package | `JsonMini` | `CsvWriter`, `AvailabilityReport` |
| Foreground rule | Implemented and tested in the **debug** spike tracker | Production `ForegroundDetector` (T036) |
| Channel conversion | Code + 6 unit tests against 3GPP reference points | Device validation of the tables (T095) |
| Manifests | Debug manifest has location, phone, FGS, notifications, network state | Release manifest has no permissions yet (T041) |
| Rule changes from S24 evidence | Written up and proposed | Owner decision, then spec/plan/dictionary/tasks edits |

---

## 10. Not started

- **US1** Start/stop session (T033–T041): `ForegroundDetector`, `SessionManager`, `CollectionService`, consent flow, Start/Stop UI, release manifest.
- **US2** Complete rows (T042–T061): `TelephonySource`, `LocationSource`, `NetworkSource`, mappers, `CaClassifier`, `RowAssembler`, `Sampler`, settings, permission-revocation handling.
- **US3** Rate estimate (T062–T070): `RateEstimator`, `Tier3CounterSource`, `ProbeVpnService`, `Forwarder`, `SniParser`, `DnsParser`, VPN availability.
- **US4** Watch time + CDN host (T071–T076).
- **US5** CSV + availability report export, session deletion (T077–T083).
- **US6** Live screen (T084–T086).
- **Field validation** (T087–T096) and `validation.md` (VERIFIED / PARTIAL / UNVERIFIED per field).
- **Polish** (T097–T102): release cleanup, overhead pass, quickstart run, final lint, dependency and privacy audits.
- Instrumented tests (`app/src/androidTest/` does not exist yet).

---

## 11. Complete plan for the coming days

No calendar dates were agreed with the owner. The order below follows `tasks.md` dependencies and
the agreed T029 plan. The "Step" numbers are the suggested sequence, not dates.

### 11.1 Dependency graph of the remaining work

```mermaid
flowchart TD
    classDef done fill:#c8e6c9,stroke:#2e7d32,color:#000
    classDef next fill:#bbdefb,stroke:#1565c0,color:#000
    classDef todo fill:#e0e0e0,stroke:#616161,color:#000

    T028["T028 S1 S2 S3 S6 S7 recorded"]:::done
    DEC["Owner decides 2 rule changes<br/>+ stray text in tasks.md"]:::next
    T029["T029 S4 VPN forwarder spike"]:::next
    T030["T030 license review"]:::next
    T031["T031 S5 accessibility spike"]:::todo
    T032["T032 record S4 + S5,<br/>video host list, steady threshold"]:::todo
    US1["US1 T033-T041<br/>sessions, consent, FGS"]:::todo
    US2["US2 T042-T061<br/>complete rows (MVP)"]:::todo
    US3["US3 T062-T070<br/>rate estimate"]:::todo
    US4["US4 T071-T076<br/>watch time, CDN host"]:::todo
    US5["US5 T077-T083<br/>CSV + report export"]:::todo
    US6["US6 T084-T086<br/>live screen"]:::todo
    VAL["T087-T096 field validation<br/>on 2+ phones"]:::todo
    POL["T097-T102 polish + audits"]:::todo

    T028 --> T029 & T031 & US1
    DEC --> US2
    T029 --> T030 --> T032
    T031 --> T032
    T028 --> US2
    US1 --> US2
    T032 --> US3 & US4
    US2 --> US3 & US4 & US5 & US6
    US3 & US4 & US5 & US6 --> VAL --> POL
```

Note: by `tasks.md`, US1/US2 need only T028 (done); the checkpoint text says all of S1–S7 should
be done before user stories. The session log plans S4/S5 first, then 8d (US1 + US2).

### 11.2 Step-by-step plan

**Step 1: Owner decisions (before any rule-touching code)**
- Approve or reject rule change (a): NR signal from `SignalStrength` in 5G NSA (touches FR-004b, plan Signal row, dictionary rows 34–36, T052, T044).
- Approve or reject rule change (b): count only bandwidth entries > 0 (touches FR-011, plan CA rule, dictionary rows 31/33, T045, T055).
- OK to remove stray text in `tasks.md` line 89; optionally fix stale wording in `plan.md` (P5).

**Step 2: T029, spike S4 (agreed plan)**

```mermaid
flowchart LR
    subgraph S24["S24 Ultra on 5G (debug build)"]
        FB["Facebook<br/>katana (+ lite if installed)"]
        TUN["TUN interface<br/>S4SpikeVpnService<br/>addAllowedApplication(Facebook only)"]
        subgraph FWD["Pure-Java user-space forwarder"]
            PAR["IPv4 + IPv6 parser"]
            TCP["TCP relay"]
            UDP["UDP relay (incl. QUIC)"]
            DNS["DNS relay + answer parser"]
            SNI["TLS ClientHello SNI +<br/>QUIC Initial SNI parser"]
        end
        PS["protect()-ed sockets"]
        LOGS["S4 log: per-flow bytes/s, host names,<br/>stalls/drops, battery every 10 s.<br/>NO payload stored"]
        NSM["NetworkStatsManager<br/>query for Facebook UID (comparison)"]
    end
    NET["5G network / Facebook CDN"]
    FB --> TUN --> PAR
    PAR --> TCP & UDP & DNS
    TCP --> SNI
    UDP --> SNI
    TCP & UDP & DNS --> PS --> NET
    NET --> PS
    SNI --> LOGS
    DNS --> LOGS
    TCP & UDP --> LOGS
    NSM --> LOGS
```

- Claude builds (debug source set only): `S4SpikeVpnService`, the forwarder above, JUnit tests for
  IP/TCP/UDP/DNS/TLS/QUIC parsers, a "Start S4" button in FbRP Spikes, an S4 section in
  `tools/spike/README.md`.
- **Pre-requisite to solve:** Facebook is not installed in the S24's main user (D17). Install it in
  the main user (not Secure Folder) or run S4 on the A72 instead; the owner decides.
- Smoke test with the tester (first start shows the system VPN dialog: tap OK).
- Tester runs (~30 min): Wi-Fi off, 5G mobile data, battery > 50 % and **unplugged**, no other VPN,
  **Private DNS off** (restore after), Facebook logged in, screen timeout 10 min.
  Run A: VPN off, 10 min Reels (battery start/end, stalls). Run B: VPN on, same, plus any difference
  in Reels. Pull logs.
- Claude writes `evidence/S4-summary.md`.

**Step 3: T030** license review → `evidence/S4-license-review.md` (NetGuard and PCAPdroid are GPL-3;
decision: write our own).

**Step 4: T031** spike S5: debug accessibility service limited to Facebook packages, logging only
window class names and view-id names (no text) while switching feed ↔ Reels.

**Step 5: T032** record S4 and S5 in `research.md`; fill `video_host_patterns.txt` only with hosts
seen in S4; recalibrate the steady-window threshold (CV ≤ 0.5 is provisional); update plan.md
where contradicted.

**Step 6: Phase 8d, MVP = US1 + US2**
- US1: `ForegroundDetector` (per-activity rule, 500 ms), `SessionManager`, `CollectionService`
  (location FGS, started from the visible activity), consent screens, Start/Stop, release manifest
  (no `ACCESS_BACKGROUND_LOCATION`).
- US2: `TelephonySource` (`requestCellInfoUpdate()` every tick), mappers, `CaClassifier`,
  `NetworkSource`, `DeviceBatteryMapper`, `RowAssembler`, `Sampler` (batched writes), settings,
  revocation/no-service paths. Tests T042–T050.
- Checkpoint: `testDebugUnitTest` + `assembleDebug` green; run on the phone.

**Step 7: Phase 8e**
- US3 (rate) and US4 (watch time, CDN host) using the S4/S5 decisions.
- US5 (CSV + availability report via SAF; `sync_state` → EXPORTED; delete one / all sessions).
- US6 (live screen with all 44 fields and availability indicators).

**Step 8: Field validation (T087–T096)** on ≥ 2 phones: the 7 NOT COLLECTABLE fields always NULL;
CA wording (0 hits of "active"); 3 CA + 3 non-CA runs vs dumpsys; SC-001 row count (≥ 570 rows per
10 min), SC-004 stalls (≤ 1 extra per 10 min), SC-007 (< 3 min to a running session), SC-008
battery; `validation.md` per field.

**Step 9: Polish (T097–T102)**: no spike code in release, tick < 50 ms, quickstart end to end,
final lint + merged-manifest check, dependency audit (no ads/analytics), privacy audit (no payload,
no on-screen text).

**Also still to do:** S1 on a non-Samsung phone; observe 5G standalone if available.

### 11.3 Success criteria to hit at the end

| ID | Criterion |
|---|---|
| SC-001 | ≥ 95 % of expected rows (≥ 570 per 10 min at 1 s) on two different phones |
| SC-002 | No fabricated value; 100 % of NULLs have a reason |
| SC-003 | Report percentages match a recount of the CSV exactly |
| SC-004 | Reels stalls with the app ≤ stalls without + 1, over 10 min |
| SC-005 | No root, no computer-granted permission, no modified Facebook |
| SC-006 | "active" never describes CA (0 occurrences) |
| SC-007 | First launch → running session in < 3 min with in-app guidance only |
| SC-008 | Battery drop per 10 min of Reels with and without the app recorded per phone |

---

## 12. Pros and cons of the application

### 12.1 Pros

| Pro | Why it matters |
|---|---|
| **Works on ordinary phones** (no root, no adb-granted permissions, no modified Facebook) | Data reflects what real users' phones experience; easy to recruit testers |
| **Honest data** (NULL + one of 7 reasons, sentinels never stored, 7 fields declared not collectable) | Analysts know *why* a value is missing; no silent zeros or fake values |
| **Evidence-based design** (7 spikes on real phones before building) | Several wrong assumptions were caught early (stale SignalStrength, empty CA arrays, NR missing from CellInfo, foreground bug) |
| **CA honesty** ("reported", never "active") | Avoids a common overclaim; S2 proved the array is often wrong |
| **Public APIs only** | Survives Android updates better; passes store/ethics review more easily |
| **Privacy by design** (local storage, export only by user, no payloads, host names only, no ads/analytics) | Lower ethical and legal risk |
| **Testable core** (pure-Java logic, 34 JUnit tests today, manifest guard) | Rules are checked automatically on every build |
| **Full traceability** (constitution → spec → plan → tasks → evidence, all in git) | Every decision can be traced; easy handoff to people or AI agents |
| **Availability report per session** | Shows per field how often it was measured on that phone |
| **Raw channel numbers kept** (`earfcn`, `nrarfcn`) | MHz values can be re-derived if a 3GPP table is corrected |

### 12.2 Cons and limitations

| Con | Impact |
|---|---|
| **7 of 44 fields can never be collected** (player internals: reel #, quality, buffer, resolution, URL, playing bitrate) | Direct QoE metrics are missing; only proxies exist |
| **Rate estimate is network throughput, not video bitrate**; bursts from adaptive streaming distort short windows | Must always be labelled as an estimate; HIGH confidence needs VPN + steady window + matched host |
| **VPN dependency for tier2** | Only one VPN at a time; user must accept a dialog; adds overhead and may change Facebook's behaviour; QUIC/ECH may hide host names; highest engineering risk (not yet proven) |
| **Device-dependent radio data** (CQI never, RSSI capped, NR identity missing in 5G NSA, bandwidth arrays empty or stale) | Some columns will be mostly NULL on some phones; results vary by manufacturer |
| **CA only "reported"** | Cannot prove CA is in use; in 5G NSA cannot separate CA from LTE–NR dual connectivity |
| **Sampling limits**: radio refreshes ~every 2 s, location ~every 2 s with Facebook in front | 1 s rows repeat values; lat/lon is 1–3 s old (up to ~10 s) |
| **Watch time is approximate** | Cannot see pause, mute or in-app paging; accessibility-based detection is optional and unproven (S5) |
| **Many special permissions** (location, phone, notifications, Usage access, VPN, optional accessibility) | Longer onboarding; SC-007 (< 3 min) must be proven |
| **Android-only**, Facebook-only, no server back end in v1 | Manual export; no iOS |
| **Limited device coverage so far** (two Samsung phones, no 5G SA) | Results may not generalise until more phones are tested |
| **Battery/overhead not yet measured** | SC-004 and SC-008 still open |
| **Ethics/terms review required** before field use (Meta's terms, institution, data-protection law) | Organisational dependency outside the code |

---

## 13. Open decisions waiting for the project owner

1. **Rule change (a), 5G NSA NR source.** In NSA the NR cell never appears in CellInfo; NR
   SS-RSRP/RSRQ/SINR exist only in `SignalStrength.getCellSignalStrengths()`
   (`CellSignalStrengthNr`). Proposal: LTE values stay from the registered CellInfo; NR signal
   values come from `SignalStrength` when no NR CellInfo is listed; `nr_pci`/`nr_frequency` stay
   NULL + DDNR. Touches spec FR-004b, plan Signal row, dictionary rows 34–36, T052, T044.
2. **Rule change (b), bandwidth entries of 0.** `getCellBandwidths()` returned `[20000,0]`.
   Proposal: FR-011 counts only entries > 0. Touches FR-011, plan CA rule, dictionary rows 31/33,
   T045, T055.
3. **Stray text** `...may start.bvfnj h` at `tasks.md` line 89: remove?
4. **S4 phone:** the S24 has no Facebook in the main user. Install it there, or use the A72?
5. **Stale wording in `plan.md`** (compileSdk "provisionally 36", JDK "17 or 21", row 23 note):
   update to match reality?

---

## 14. Environment, build and how to resume

| Item | Value |
|---|---|
| OS | Windows 11 Pro |
| Android Studio | 2026.2.2 (`C:\Program Files\Android\Android Studio`) |
| Build JDK | Studio JBR, OpenJDK 25 (app targets Java 17) |
| Android SDK | platform android-37, build-tools 36.0.0, adb 37.0.3 |
| AGP / Gradle | 9.5.3 / 9.8.1 (wrapper) |
| Libraries | appcompat 1.7.1, material 1.13.0, constraintlayout 2.2.1, Room 2.7.2, play-services-location 21.3.0, JUnit 4.13.2 |
| Spec Kit CLI | `specify` 1.4.2 (skills in `.claude/skills/speckit-*`) |
| Remote | `https://github.com/Abdelrahman-Zaka/My-speckit-trial.git`, branch `001-fb-radio-telemetry` |

```powershell
# PowerShell, from the project folder
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug     # expect 34 tests, 0 failures
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
.\gradlew.bat installDebug                        # phone connected, USB debugging on
.\tools\spike\pull-spike-logs.ps1                 # copy spike logs into evidence/
```

**Setting up on another PC:** clone, `git checkout 001-fb-radio-telemetry`, install Android Studio
+ SDK Platform 37, create git-ignored `local.properties` with `sdk.dir=...`, then run the commands
above. Phone one-time grants: `tools/spike/README.md` §0 (Precise location, Phone, Notifications,
Usage access, battery Unrestricted).

**Working agreement with the owner** (from `SESSION_LOG.md` §0):
- Explain in plain language; short tables are welcome.
- After every tester run: pull the logs, check them thoroughly, report anything strange honestly,
  including your own mistakes. Ask where the run was (indoors/outdoors) and the network icon.
- Record every run, finding and fix in `SESSION_LOG.md`.
- Change spec/plan/contracts only where evidence contradicts them, and ask first.
- Commit and push only when asked; commit messages end with the Co-Authored-By line.
- No personal names, emails or phone-owner details in files or commits.

**Other pitfalls:** `pkill -f` inside an adb command containing the same name kills its own shell;
background jobs need `setsid nohup ... < /dev/null &`; always use `--user 0` because of Samsung
Secure Folder (user 150); set the app's battery to Unrestricted on Samsung.

---

## 15. File map and glossary

### 15.1 Files

| Path | Content |
|---|---|
| `SpecKit_Facebook_Telemetry_Android_Guide.md` (+ PDF) | Original guide, source of truth |
| `CLAUDE.md` | Instructions for Claude Code in this repo |
| `SESSION_LOG.md` | Project memory: decisions, runs, pitfalls, next task |
| `PROJECT_CONTEXT.md` | This file |
| `.specify/memory/constitution.md` | Constitution v1.1.0 |
| `specs/001-fb-radio-telemetry/spec.md` | User stories, FRs, SCs, 44-field dictionary |
| `specs/001-fb-radio-telemetry/plan.md` | Design, APIs, permissions, rules, Constitution Check |
| `specs/001-fb-radio-telemetry/research.md` | API verification, decisions D1–D7, spike results |
| `specs/001-fb-radio-telemetry/data-model.md` | Room entities, enums, V1–V9 |
| `specs/001-fb-radio-telemetry/contracts/` | `data-dictionary.md`, `csv-schema.md` |
| `specs/001-fb-radio-telemetry/tasks.md` | 102 tasks (T001–T028 done) |
| `specs/001-fb-radio-telemetry/checklists/` | requirements (16/16), data-integrity (30/30) |
| `specs/001-fb-radio-telemetry/evidence/` | Spike logs + `S1/S2/S3/S6/S7-summary.md` |
| `app/src/main/java/com/example/fbradioprobe/` | App code (phase 8a) |
| `app/src/debug/java/com/example/fbradioprobe/spike/` | Spike tools (debug only) |
| `app/src/test/`, `app/src/testDebug/` | JUnit tests |
| `app/schemas/` | Room schema JSON |
| `tools/spike/` | Runbook, `spike-capture.ps1`, `s2cap.sh`, `pull-spike-logs.ps1` |

### 15.2 Glossary

| Term | Meaning |
|---|---|
| RSRP / RSRQ / SINR (RSSNR) | LTE reference-signal power, quality, signal-to-noise ratio |
| RSSI | Total received signal strength |
| CQI | Channel quality indicator (never reported on the test phones) |
| TA | Timing advance; 1 LTE step ≈ 78.12 m |
| PCI / cell_id (ECI, NCI) | Physical cell id / global cell identity |
| EARFCN / NRARFCN | LTE / NR channel numbers (converted to MHz via 3GPP TS 36.101 / 38.104) |
| CA | Carrier aggregation: several carriers serving one phone |
| 5G NSA / EN-DC | 5G non-standalone: NR attached to an LTE anchor cell |
| 5G SA | 5G standalone: NR cell is the serving cell (not yet observed) |
| FGS | Foreground service (persistent notification) |
| SAF | Storage Access Framework (user picks where to save) |
| SNI | Server Name Indication: host name in the TLS/QUIC handshake |
| Spike | Short experiment on a real phone to answer one technical question |
| DDNR, NAR, NAS, NCR, NS, PD, PL | NULL reason codes (§3.3) |
