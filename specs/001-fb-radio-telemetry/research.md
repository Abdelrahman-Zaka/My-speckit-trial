# Research: FbRadioProbe

**Feature**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Date**: 2026-12-06 | **Spike results S1–S3, S6, S7**: 2026-12-08

Rules for this file: spike **Results** sections stay empty until real logs from a physical,
non-rooted phone are pasted by the tester. Evidence is never invented (constitution IX).

## 1. API verification (desk research, 2026-12-06)

Checked against developer.android.com reference pages. "Added in API level" was not visible in the
fetched pages; every API listed is from API ≤ 30 by the guide's account, so it is available at
minSdk 31, and lint `NewApi` (as error) will confirm at build time.

| API | Permission stated on the reference page | Notes |
|---|---|---|
| `CellSignalStrengthLte` getRsrp/getRsrq/getRssnr/getCqi/getTimingAdvance/getRssi/getLevel | not stated | Ranges: RSRP −140..−43 dBm; RSSNR −20..+30 dB; RSSI −113..−51; CQI 0..15; TA 0..1282, UNAVAILABLE with no RRC connection |
| `CellIdentityLte` getCi/getPci/getEarfcn/getBands/getBandwidth/getMccString/getMncString | not stated | `getBands()` returns empty array if unavailable |
| `CellSignalStrengthNr` getSsRsrp/getSsRsrq/getSsSinr | not stated | SS-RSRP −156..−31; SS-RSRQ −43..20; SS-SINR −23..40; UNAVAILABLE if unreported |
| `CellIdentityNr` getNci/getPci/getNrarfcn/getBands | not stated | NCI 36-bit long, `UNAVAILABLE_LONG`; PCI 0..1007; NRARFCN 0..3279165 |
| `ServiceState.getCellBandwidths()` | not stated | int[] kHz of serving cells |
| `TelephonyCallback.ServiceStateListener` | full info only with `ACCESS_FINE_LOCATION` | coarse-only apps get null cell identity |
| `TelephonyCallback.CellInfoListener` | `READ_PHONE_STATE` + `ACCESS_FINE_LOCATION` | |
| `TelephonyCallback.DisplayInfoListener`, `SignalStrengthsListener` | not stated | |
| `TelephonyCallback.PhysicalChannelConfigListener` | `READ_PRECISE_PHONE_STATE` (or carrier privileges) | **forbidden** (constitution I) |
| `TelephonyManager.getDataNetworkType()` | `READ_PHONE_STATE` or `READ_BASIC_PHONE_STATE` | |
| `TelephonyManager.getAllCellInfo()` / `requestCellInfoUpdate()` | `ACCESS_FINE_LOCATION` | from Android 10 `getAllCellInfo` returns cached data; updates are rate-limited |
| `TelephonyManager.getServiceState()` | `READ_PHONE_STATE` + `ACCESS_COARSE_LOCATION` | may return null |
| `TelephonyDisplayInfo` override types | not stated | NONE, LTE_CA, LTE_ADVANCED_PRO, NR_NSA, NR_NSA_MMWAVE (deprecated 31), NR_ADVANCED; "for market branding or visualization purposes only" |
| `TrafficStats.getUidRxBytes()` | not stated | returns UNSUPPORTED (−1) for other UIDs "for privacy reasons" |
| `VpnService.Builder.addAllowedApplication()` | service needs `BIND_VPN_SERVICE` | throws `NameNotFoundException` if package not installed; cannot be mixed with `addDisallowedApplication` |
| `NetworkStatsManager.queryDetailsForUid()` / `querySummary()` | other apps' stats need `PACKAGE_USAGE_STATS` (Usage access) | buckets coarse (only buckets fully inside the range) |
| `UsageStatsManager.queryEvents()` | `PACKAGE_USAGE_STATS` (Usage access) | `ACTIVITY_RESUMED`=1, `ACTIVITY_PAUSED`=2 |
| Foreground service type `location` (API 34+) | manifest `FOREGROUND_SERVICE_LOCATION` + `FOREGROUND_SERVICE`; runtime COARSE or FINE granted; location enabled | cannot be started while app is in background (unless background location granted) |

## 2. Decisions

### D1 – Carrier aggregation source

- **Decision**: `ServiceState.getCellBandwidths()` is the only TRUE/FALSE source;
  `TelephonyDisplayInfo` `LTE_CA` / `LTE_ADVANCED_PRO` only sets `ca_source`=DISPLAY_INFO_INDICATOR
  with `ca_flag` NULL.
- **Rationale**: public API; the display override is documented as branding/visualization only.
- **S2 result (2026-12-08)**: confirmed. 69 % of the samples with an empty bandwidth array had 2
  or 3 serving carriers, and 10 % of the samples listing 3 carriers had fewer; the display
  override showed LTE_CA with 1 serving carrier in 118 samples. Empty stays NULL, TRUE stays
  "reported".
- **Alternatives rejected**: `PhysicalChannelConfigListener` (privileged), hidden
  `isUsingCarrierAggregation()` (non-SDK), `ServiceState.toString()` parsing (constitution V).

### D2 – Frequency representation

- **Decision**: store raw `earfcn` / `nrarfcn` (supporting columns) and derived MHz in
  `frequency` / `nr_frequency`; derive band from the channel when `getBands()` is empty.
- **Rationale**: raw values allow re-derivation if a table is corrected.
- **Implementation**: pure-Java `ChannelConverter` with tables from 3GPP TS 36.101 (E-UTRA
  `F_DL = F_DL_low + 0.1 × (N_DL − N_Offs-DL)`) and TS 38.104 (`F_REF = F_REF-Offs + ΔF_Global ×
  (N_REF − N_REF-Offs)`), unit-tested against published examples.

### D3 – Storage and null reasons

- **Decision**: Room entity with nullable boxed types; `null_reasons` as a flat JSON object
  string `{"field":"REASON",...}` written by a small dependency-free serializer (`JsonMini`).
- **Rationale**: pure-Java and JUnit-testable (org.json is a stub in local unit tests).

### D4 – Sampling

- **Decision**: single-threaded `ScheduledExecutorService` tick (default 1 s) + event ticks
  (cell change, network type change, Facebook foreground change); batched inserts.
- **S7 result (2026-12-08)**: on the A72 the modem refreshes serving-cell values about every 2 s;
  `requestCellInfoUpdate()` answers in about 27 ms with data about 1 s old. The 1 s tick stays;
  each radio value usually appears in 2 consecutive rows. LTE signal fields come from the fresh
  CellInfo, not from `getSignalStrength()` (S1 note 4).

### D5 – Rate estimation

- **Decision**: tier2 via `VpnService` limited to Facebook packages; tier3 via device-wide
  `TrafficStats` deltas while Facebook is foreground; 5 s smoothing window.
- **Open**: forwarding feasibility, QUIC/SNI visibility, overhead, build vs reuse → S4.
  Reuse candidates must be license-checked before adoption (GPL-licensed forwarders would impose
  GPL on the app); this is recorded, not assumed.

### D6 – Watch time

- **Decision**: default basis FACEBOOK_FOREGROUND (Usage access); optional accessibility basis
  REELS_SCREEN_VISIBLE only if S5 succeeds.

### D7 – Location while Facebook is in front

- **Decision**: location-type foreground service started from the visible activity; no
  `ACCESS_BACKGROUND_LOCATION` unless S3 proves it necessary.
- **S3 result (2026-12-08)**: not necessary. Location and cell info kept flowing with Facebook in
  front, in the background and with the screen locked, without the permission. Decision confirmed.

## 3. Research spikes (run on a physical, non-rooted phone with a SIM)

Evidence files live in `specs/001-fb-radio-telemetry/evidence/`.

### S1 – Per-field availability of DEVICE-DEPENDENT fields

- **Question**: Which of rsrp, rsrq, sinr, cqi, rssi, timing_advance, cell_id, pci, band,
  frequency, cell_bandwidths, nr_rsrp, nr_rsrq, nr_sinr, nr_pci, nr_frequency are reported on each
  test phone?
- **Method**: debug logger dumps every `CellInfo`, `SignalStrength`, `ServiceState` bandwidth array
  and display override once per second for 10 minutes on ≥ 2 phones from different manufacturers
  (outdoors and indoors, LTE and 5G if available).
- **Evidence**: `evidence/S1-SM-A725F-20261208-102222.log` (run A, outdoors),
  `evidence/S1-SM-A725F-20261208-092234.log` (run B, indoors), `evidence/S1-summary.md`.
- **Results** (Samsung Galaxy A72 SM-A725F, Android 14, LTE only, network icon 4G+; one phone so
  far):
  - Reported in every tick that had a serving cell (100 % outdoors; 73 % indoors because the first
    154 ticks returned an empty cell list for an unknown reason): rsrp, rsrq, sinr (RSSNR), rssi,
    timing_advance (99 % outdoors), cell_id, pci, band (`getBands()` [1] or [3]), frequency
    (EARFCN 500 and 1850).
  - **Never reported**: cqi (0 % in both runs), `CellIdentityLte.getBandwidth()`.
  - cell_bandwidths non-empty in 28 % of ticks outdoors and 0 % indoors, although the display
    showed LTE_CA in almost all ticks (see S2).
  - RSSI was exactly −51 dBm (top of the range) in 89 % of outdoor ticks: capped, read as
    "−51 or stronger".
  - `getSignalStrength()` was stale (up to 59 s) and disagreed with fresh CellInfo; signal fields
    must come from `requestCellInfoUpdate()` CellInfo.
  - Second phone, Samsung Galaxy S24 Ultra SM-S928B, Android 17, 5G NSA
    (`evidence/S1-SM-S928B-20261208-192927.log`, outdoors, 600 ticks; `evidence/S1-SM-S928B-20261208-195104.log`, indoors, 589 ticks): LTE fields as on the A72 (cqi never,
    RSSI always −51). **No NR cell in any CellInfo list**; nr_rsrp/nr_rsrq/nr_sinr were reported
    only through `SignalStrength` (`CellSignalStrengthNr`) in 100 % of ticks, fresh (median
    0.6 s); nr_pci and nr_frequency never reported. `getCellBandwidths()` returned `[20000,0]`
    (an entry of 0 kHz) in 34 % of ticks outdoors, else empty; indoors `[20000,20000,10000]` in
    100 %. Indoors NR values were present in 99.5 % of ticks (the NR leg dropped briefly 3 times).
  - Still open: a non-Samsung phone; standalone 5G.

### S2 – Carrier aggregation reporting

- **Question**: How do `getCellBandwidths()` values track CA conditions; is there lag or
  stickiness; what can and cannot be concluded?
- **Method**: log bandwidths every second under known CA / non-CA conditions; at the same moments
  capture `adb shell dumpsys telephony.registry` on the PC; compare.
- **Evidence**: `evidence/S2-SM-A725F-20261208-100959.log` (app),
  `evidence/S2-dumpsys-20261208-102159.txt` (PC reference), `evidence/S2-summary.md`; first attempt
  `evidence/S2-SM-A725F-20261208-093412.log` (observation only).
- **Results** (A72, LTE, 2026-12-08):
  - The app's array equals the system's in 669 of 672 samples, so the app adds no lag of its own.
  - **Lag and stickiness are large.** Compared with the number of serving carriers in dumpsys:
    281 of the 409 samples with an empty array (69 %) had 2 or 3 serving carriers, for up to
    about 7 min at a time (in the first attempt about 18 min, until the phone re-registered);
    27 of the 260 samples listing 3 carriers (10 %) had fewer.
  - The display override is not reliable either: LTE_CA with 1 serving carrier in 118 dumpsys
    samples, NONE with 3 in 4.
  - Conclusions: length ≥ 2 may only be called "reported multiple serving cells" and can be
    stale; empty must be NULL, never FALSE; display LTE_CA is an indicator only. These are the
    existing rules; no change to the plan.

### S3 – Location and cell info while Facebook is foreground

- **Question**: Does a location-type foreground service keep location and cell info flowing while
  Facebook is in front, or is `ACCESS_BACKGROUND_LOCATION` needed?
- **Method**: start the FGS from the activity, switch to Facebook for 10 minutes, log the age of
  each location fix and cell-info update.
- **Evidence**: `evidence/S3-SM-A725F-20261208-143255.log`, `evidence/S3-summary.md`.
- **Results** (A72, 2026-12-08, no `ACCESS_BACKGROUND_LOCATION`):
  - Facebook in front for 10 min: 280 fused fixes (about 1 every 2.1 s although 1 s was
    requested), fix age avg 2.8 s, max 10.6 s; passive cell-info callback about every 2 s;
    `requestCellInfoUpdate()` answered every time in about 27 ms.
  - Background with screen on: about 1 fix per second. Screen locked: fixes and cell info slower,
    age up to about 9 s.
  - The service stayed a foreground service throughout. **`ACCESS_BACKGROUND_LOCATION` is not
    needed** (D7 confirmed). A row's lat/lon is the latest fix, typically 1 to 3 s older than the
    row at a 1 s tick.

### S4 – VPN forwarding feasibility and rate estimation

- **Question**: Can a local `VpnService` forward all Facebook traffic (TCP, UDP, DNS, QUIC) without
  breaking playback; is SNI visible (QUIC/ECH); what overhead; is `NetworkStatsManager`
  granularity usable; build or reuse (license)?
- **Method**: prototype forwarder limited to Facebook; play Reels 10 minutes with and without VPN;
  log flows, bytes, SNI/DNS names, stalls, battery; query `NetworkStatsManager` buckets.
- **Evidence**: `evidence/S4.log`, `evidence/S4-summary.md`, `evidence/S4-license-review.md`.
- **Results**: _pending real device evidence_

### S5 – Reels screen detection via accessibility

- **Question**: Do Facebook Reels screens expose a stable, content-free signal (window class or
  view id) to an accessibility service?
- **Method**: debug accessibility service restricted to Facebook packages logs only window
  class names and view-id resource names (no text) while switching between feed and Reels.
- **Evidence**: `evidence/S5.log`, `evidence/S5-summary.md`.
- **Results**: _pending real device evidence_

### S6 – Foreground detection latency

- **Question**: How quickly do `ACTIVITY_RESUMED`/`ACTIVITY_PAUSED` events for Facebook appear via
  `UsageStatsManager.queryEvents()`?
- **Method**: poll every 500 ms; tester switches apps 20 times while noting times; compare.
- **Evidence**: `evidence/S6-SM-A725F-20261208-181427.log` +
  `evidence/S6-events-20261208-182259.txt` (run 2), `evidence/S6-SM-A725F-20261208-175816.log`
  (run 1), `evidence/S6-summary.md`. Reference: the system event log, not hand-noted times.
- **Results** (A72, Facebook 589.0.0.103.55, 2026-12-08):
  - Run 2, 20 visits: Facebook to front detected in 0.29 s median (worst 0.52 s), leaving in
    0.31 s median (worst 0.56 s). Run 1, 10 visits: 0.52 s and 0.24 s median, worst 1.66 s on a
    cold start. No switch missed.
  - **Rule needed**: when Facebook moves between its own screens, the old screen's STOPPED
    arrives after the new screen's RESUMED. Treating any Facebook PAUSED/STOPPED as "left" gave a
    9.3 s false "not in front". Facebook is in front while the Facebook activity that resumed last
    has not paused or stopped; another app's RESUMED means it left (plan.md updated).

### S7 – Achievable cell-info sampling interval

- **Question**: How often do `requestCellInfoUpdate()` / `CellInfoListener` deliver fresh values?
- **Method**: request every 1 s for 10 minutes; log callback times and whether values changed.
- **Evidence**: `evidence/S7-SM-A725F-20261208-183058.log`, `evidence/S7-summary.md`.
- **Results** (A72, LTE, 2026-12-08; 5 min still, 5 min Facebook while walking outdoors):
  - 603 of 603 requests answered, median 27 ms; data about 1 s old.
  - Values changed on 48 % of 1 s requests; median 2.02 s between changes (max 6.1 s), the same
    still and walking. The passive listener fires at the same 2 s rhythm.
  - Achievable interval: about 2 s of fresh data; keep the 1 s tick (D4). No handover happened,
    so cell-change event ticks were not exercised.
