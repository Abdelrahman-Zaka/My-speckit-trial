# Contract: Data Dictionary (schema_version 1)

Normative for code (`DataDictionary.java`), storage, live screen, CSV and availability report.
CSV column = position in the CSV header (1-based). Reason codes: NCR = NOT_COLLECTABLE_NON_ROOT,
PD = PERMISSION_DENIED, PL = PERMISSION_LIMITED, DDNR = DEVICE_DID_NOT_REPORT,
NAR = NOT_APPLICABLE_RAT, NS = NO_SERVICE, NAS = NOT_APPLICABLE_STATE (constitution v1.1.0).

| # / CSV col | Field | Class | Source (public SDK) | NULL rule |
|---|---|---|---|---|
| 1 | `timestamp` | DIRECT | `System.currentTimeMillis()` (+ elapsedRealtimeNanos for ordering) | never NULL |
| 2 | `segment_start_timestamp` | DIRECT | app clock at segment start (FR-004a) | no segment yet → NAS |
| 3 | `lat` | DIRECT | FusedLocationProviderClient / LocationManager | no permission → PD; no fix → DDNR |
| 4 | `lon` | DIRECT | same | same |
| 5 | `reel_number` | NOT_COLLECTABLE | none | always NCR |
| 6 | `reel_duration` | NOT_COLLECTABLE | none | always NCR |
| 7 | `watch_duration_s` | DERIVED_OR_ESTIMATED | UsageStatsManager foreground time (+ optional accessibility) | Usage access denied → PD |
| 8 | `current_quality_label` | NOT_COLLECTABLE | none | always NCR |
| 9 | `buffer_health_s` | NOT_COLLECTABLE | none | always NCR |
| 10 | `max_resolution` | NOT_COLLECTABLE | none | always NCR |
| 11 | `reel_url` | NOT_COLLECTABLE | none | always NCR |
| 12 | `cdn_host` | DERIVED_OR_ESTIMATED | VpnService: TLS SNI / DNS answer | VPN declined → PD; SNI hidden / no flow → DDNR |
| 13 | `playing_bitrate_kbps` | NOT_COLLECTABLE | none | always NCR |
| 14 | `estimated_bitrate_kbps` | DERIVED_OR_ESTIMATED | tier2 VpnService per-flow bytes; tier3 TrafficStats deltas | source none → per data-model.md V7 (NAS / PD / DDNR) |
| 15 | `bitrate_source` | GENERATED | app rule FR-015a | never NULL |
| 16 | `bitrate_confidence` | GENERATED | app rule FR-015b | source none → same reason as 14 |
| 17 | `operator` | DIRECT | TelephonyManager `getNetworkOperatorName()`/`getNetworkOperator()` | no service → NS |
| 18 | `network_type` | DIRECT | `getDataNetworkType()` + `TelephonyDisplayInfo` | READ_PHONE_STATE denied → PD |
| 19 | `rsrp` | DEVICE_DEPENDENT | `CellSignalStrengthLte.getRsrp()` | UNAVAILABLE → DDNR; not LTE → NAR; no service → NS |
| 20 | `rsrq` | DEVICE_DEPENDENT | `CellSignalStrengthLte.getRsrq()` | as 19 |
| 21 | `sinr` | DEVICE_DEPENDENT | `CellSignalStrengthLte.getRssnr()` | as 19 |
| 22 | `cqi` | DEVICE_DEPENDENT | `CellSignalStrengthLte.getCqi()` | as 19 |
| 23 | `signal_level` | DIRECT | `CellSignalStrength.getLevel()` of the registered cell in the latest `requestCellInfoUpdate()` / `CellInfoListener` result (not `SignalStrength.getLevel()`: stale up to 59 s and disagreeing with CellInfo in spike S1) | no service → NS; no registered cell → DDNR |
| 24 | `timing_advance` | DEVICE_DEPENDENT | `CellSignalStrengthLte.getTimingAdvance()` | as 19 (UNAVAILABLE when idle) |
| 25 | `est_cell_distance` | DERIVED_OR_ESTIMATED | `timing_advance × 78.12 m` | same reason as `timing_advance` |
| 26 | `rssi` | DEVICE_DEPENDENT | `CellSignalStrengthLte.getRssi()` | as 19 |
| 27 | `cell_id` | DEVICE_DEPENDENT | `CellIdentityLte.getCi()` / `CellIdentityNr.getNci()` | coarse only → PL; fine denied → PD; UNAVAILABLE → DDNR |
| 28 | `pci` | DEVICE_DEPENDENT | `CellIdentityLte.getPci()` | as 27 |
| 29 | `band` | DEVICE_DEPENDENT | `CellIdentityLte.getBands()`; fallback from EARFCN | as 27; empty and no channel → DDNR |
| 30 | `frequency` | DEVICE_DEPENDENT | `CellIdentityLte.getEarfcn()` → MHz (TS 36.101) | as 27 |
| 31 | `ca_flag` | DERIVED_OR_ESTIMATED | `ServiceState.getCellBandwidths()` length (FR-011) | empty / no ServiceState → DDNR (or NS without service) |
| 32 | `ca_source` | GENERATED | app rule | never NULL |
| 33 | `cell_bandwidths` | DEVICE_DEPENDENT | `ServiceState.getCellBandwidths()` | empty → DDNR; no service → NS |
| 34 | `nr_rsrp` | DEVICE_DEPENDENT | `CellSignalStrengthNr.getSsRsrp()` | no NR cell reported → NAR; UNAVAILABLE → DDNR |
| 35 | `nr_rsrq` | DEVICE_DEPENDENT | `CellSignalStrengthNr.getSsRsrq()` | as 34 |
| 36 | `nr_sinr` | DEVICE_DEPENDENT | `CellSignalStrengthNr.getSsSinr()` | as 34 |
| 37 | `nr_pci` | DEVICE_DEPENDENT | `CellIdentityNr.getPci()` | as 34; coarse only → PL |
| 38 | `nr_frequency` | DEVICE_DEPENDENT | `CellIdentityNr.getNrarfcn()` → MHz (TS 38.104) | as 37 |
| 39 | `app_foreground` | DIRECT | UsageStatsManager events for `com.facebook.katana` / `com.facebook.lite` | Usage access denied → PD |
| 40 | `session_id` | GENERATED | `UUID.randomUUID()` | never NULL |
| 41 | `device_model` | DIRECT | `Build.MANUFACTURER` + `Build.MODEL` | never NULL |
| 42 | `os_version` | DIRECT | `Build.VERSION.RELEASE` + `SDK_INT` | never NULL |
| 43 | `battery_pct` | DIRECT | `BatteryManager.BATTERY_PROPERTY_CAPACITY` | returns min value → DDNR |
| 44 | `sync_state` | GENERATED | app (PENDING → EXPORTED) | never NULL |

Supporting columns: 45 `transport`, 46 `null_reasons`, 47 `watch_duration_basis`,
48 `schema_version`, 49 `earfcn`, 50 `nrarfcn`.

Source and confidence of DERIVED OR ESTIMATED fields (constitution III):

| Field | Source (per row or static) | Confidence (per row or static) |
|---|---|---|
| `watch_duration_s` | per row: `watch_duration_basis` | static: approximate (LOW) – cannot see pause, mute or in-app paging |
| `cdn_host` | static: TLS SNI, else DNS answer for the flow's server address | static: host name exact when present; LOW as an identifier of *video* traffic unless pattern-matched (plan §Video-host matching) |
| `estimated_bitrate_kbps` | per row: `bitrate_source` | per row: `bitrate_confidence` |
| `est_cell_distance` | static: timing advance × 78.12 m | static: LOW (coarse; multipath/indoor) |
| `ca_flag` | per row: `ca_source` | static: "reported" level only (never verified in use) |

Static declarations are printed in the availability report's Notes section.

Display labels (live screen and report) that are normative:

- `ca_flag`: "Carrier aggregation (reported multiple serving cells)". The word "active" is
  forbidden.
- NOT_COLLECTABLE fields: "Not collectable on a non-rooted phone".
- `estimated_bitrate_kbps`: "Estimated network data rate (not the player bitrate)".
- `cdn_host`: "CDN host name (full URL not collectable)".
- `est_cell_distance`: "Estimated cell distance (from timing advance)".
