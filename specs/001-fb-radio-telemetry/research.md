# Research: FbRadioProbe

**Feature**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Date**: 2026-12-06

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
- **Open**: achievable cell-info refresh rate → S7.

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

## 3. Research spikes (run on a physical, non-rooted phone with a SIM)

Evidence files live in `specs/001-fb-radio-telemetry/evidence/`.

### S1 – Per-field availability of DEVICE-DEPENDENT fields

- **Question**: Which of rsrp, rsrq, sinr, cqi, rssi, timing_advance, cell_id, pci, band,
  frequency, cell_bandwidths, nr_rsrp, nr_rsrq, nr_sinr, nr_pci, nr_frequency are reported on each
  test phone?
- **Method**: debug logger dumps every `CellInfo`, `SignalStrength`, `ServiceState` bandwidth array
  and display override once per second for 10 minutes on ≥ 2 phones from different manufacturers
  (outdoors and indoors, LTE and 5G if available).
- **Evidence**: `evidence/S1-<device>.log`, `evidence/S1-summary.md` (non-NULL share per field per
  phone).
- **Results**: _pending real device evidence_

### S2 – Carrier aggregation reporting

- **Question**: How do `getCellBandwidths()` values track CA conditions; is there lag or
  stickiness; what can and cannot be concluded?
- **Method**: log bandwidths every second under known CA / non-CA conditions; at the same moments
  capture `adb shell dumpsys telephony.registry` on the PC; compare.
- **Evidence**: `evidence/S2-app.log`, `evidence/S2-dumpsys.txt`, `evidence/S2-summary.md`.
- **Results**: _pending real device evidence_

### S3 – Location and cell info while Facebook is foreground

- **Question**: Does a location-type foreground service keep location and cell info flowing while
  Facebook is in front, or is `ACCESS_BACKGROUND_LOCATION` needed?
- **Method**: start the FGS from the activity, switch to Facebook for 10 minutes, log the age of
  each location fix and cell-info update.
- **Evidence**: `evidence/S3.log`, `evidence/S3-summary.md`.
- **Results**: _pending real device evidence_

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
- **Evidence**: `evidence/S6.log`, `evidence/S6-summary.md`.
- **Results**: _pending real device evidence_

### S7 – Achievable cell-info sampling interval

- **Question**: How often do `requestCellInfoUpdate()` / `CellInfoListener` deliver fresh values?
- **Method**: request every 1 s for 10 minutes; log callback times and whether values changed.
- **Evidence**: `evidence/S7.log`, `evidence/S7-summary.md`.
- **Results**: _pending real device evidence_
