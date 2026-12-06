# Data Model: FbRadioProbe

**Feature**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Schema version**: 1

Field semantics, classes and null rules are normative in
[contracts/data-dictionary.md](contracts/data-dictionary.md); this file gives storage types.

## Entity: SessionEntity (table `session`)

| Column | Java type | Null | Notes |
|---|---|---|---|
| `session_id` | `String` (UUID v4) | no | primary key |
| `started_at` | `long` (UTC epoch ms) | no | |
| `ended_at` | `Long` | yes | NULL while running |
| `end_reason` | `String` (`EndReason`) | yes | USER_STOP / FACEBOOK_BACKGROUND_30_MIN / PROCESS_DIED |
| `sampling_interval_ms` | `int` | no | default 1000 |
| `device_model` | `String` | no | |
| `os_version` | `String` | no | |
| `schema_version` | `int` | no | 1 |

## Entity: MeasurementRow (table `measurement_row`)

Primary key: `row_id` (`long`, autoGenerate). Index on (`session_id`, `timestamp`). Foreign key
`session_id` → `session.session_id`. All dictionary columns are nullable boxed types except where
noted; a NULL value always has an entry in `null_reasons` (except GENERATED/DIRECT columns that are
never NULL).

| # | Column | Java type | Unit / format |
|---|---|---|---|
| 1 | `timestamp` | `long` | UTC epoch ms (never NULL) |
| 2 | `segment_start_timestamp` | `Long` | UTC epoch ms |
| 3 | `lat` | `Double` | degrees WGS84 |
| 4 | `lon` | `Double` | degrees WGS84 |
| 5 | `reel_number` | `Integer` | always NULL |
| 6 | `reel_duration` | `Double` | always NULL |
| 7 | `watch_duration_s` | `Double` | seconds |
| 8 | `current_quality_label` | `String` | always NULL |
| 9 | `buffer_health_s` | `Double` | always NULL |
| 10 | `max_resolution` | `String` | always NULL |
| 11 | `reel_url` | `String` | always NULL |
| 12 | `cdn_host` | `String` | host name only |
| 13 | `playing_bitrate_kbps` | `Double` | always NULL |
| 14 | `estimated_bitrate_kbps` | `Double` | kbit/s |
| 15 | `bitrate_source` | `String` (`BitrateSource`) | never NULL |
| 16 | `bitrate_confidence` | `String` (`BitrateConfidence`) | NULL when source = NONE |
| 17 | `operator` | `String` | "name (MCCMNC)" |
| 18 | `network_type` | `String` | e.g. LTE, NR, LTE+NR_NSA, UMTS, UNKNOWN |
| 19 | `rsrp` | `Integer` | dBm |
| 20 | `rsrq` | `Integer` | dB |
| 21 | `sinr` | `Integer` | dB |
| 22 | `cqi` | `Integer` | 0..15 |
| 23 | `signal_level` | `Integer` | 0..4 |
| 24 | `timing_advance` | `Integer` | TA steps |
| 25 | `est_cell_distance` | `Double` | metres (estimate) |
| 26 | `rssi` | `Integer` | dBm |
| 27 | `cell_id` | `Long` | ECI (28-bit) or NCI (36-bit) |
| 28 | `pci` | `Integer` | 0..503 |
| 29 | `band` | `String` | comma-separated band numbers |
| 30 | `frequency` | `Double` | DL MHz (from `earfcn`) |
| 31 | `ca_flag` | `Boolean` | reported multiple serving cells |
| 32 | `ca_source` | `String` (`CaSource`) | never NULL |
| 33 | `cell_bandwidths` | `String` | semicolon-separated kHz values |
| 34 | `nr_rsrp` | `Integer` | dBm |
| 35 | `nr_rsrq` | `Integer` | dB |
| 36 | `nr_sinr` | `Integer` | dB |
| 37 | `nr_pci` | `Integer` | 0..1007 |
| 38 | `nr_frequency` | `Double` | MHz (from `nrarfcn`) |
| 39 | `app_foreground` | `Boolean` | |
| 40 | `session_id` | `String` | never NULL |
| 41 | `device_model` | `String` | never NULL |
| 42 | `os_version` | `String` | "14 (API 34)" |
| 43 | `battery_pct` | `Integer` | 0..100 |
| 44 | `sync_state` | `String` (`SyncState`) | never NULL |
| S1 | `transport` | `String` (`Transport`) | never NULL |
| S2 | `null_reasons` | `String` | flat JSON object `{"field":"REASON"}` |
| S3 | `watch_duration_basis` | `String` (`WatchDurationBasis`) | never NULL |
| S4 | `schema_version` | `int` | 1 |
| S5 | `earfcn` | `Integer` | raw LTE channel |
| S6 | `nrarfcn` | `Integer` | raw NR channel |

## Enums

| Enum | Values |
|---|---|
| `NullReason` | NOT_COLLECTABLE_NON_ROOT, PERMISSION_DENIED, PERMISSION_LIMITED, DEVICE_DID_NOT_REPORT, NOT_APPLICABLE_RAT, NO_SERVICE |
| `AvailabilityClass` | DIRECT, GENERATED, DEVICE_DEPENDENT, DERIVED_OR_ESTIMATED, NOT_COLLECTABLE |
| `BitrateSource` | TIER1 (reserved, never emitted), TIER2, TIER3, NONE — CSV values `tier1/tier2/tier3/none` |
| `BitrateConfidence` | HIGH, LOW — CSV `high/low` |
| `CaSource` | SERVICE_STATE_BANDWIDTHS, DISPLAY_INFO_INDICATOR, NONE |
| `SyncState` | PENDING, EXPORTED, UPLOADED (reserved), FAILED (reserved) |
| `Transport` | CELLULAR, WIFI, NONE |
| `WatchDurationBasis` | FACEBOOK_FOREGROUND, REELS_SCREEN_VISIBLE, NONE |
| `EndReason` | USER_STOP, FACEBOOK_BACKGROUND_30_MIN, PROCESS_DIED |

## Validation rules

- V1: For every dictionary column that is NULL, `null_reasons` contains that column name with
  exactly one `NullReason` (no exceptions; see V7 for the rate columns).
- V2: Columns 5, 6, 8, 9, 10, 11, 13 are NULL with NOT_COLLECTABLE_NON_ROOT in every row.
- V3: No numeric column holds `Integer.MAX_VALUE`, `Long.MAX_VALUE`, `CellInfo.UNAVAILABLE`,
  `CellInfo.UNAVAILABLE_LONG` or a negative channel number.
- V4: `ca_flag`=TRUE ⇒ `ca_source`=SERVICE_STATE_BANDWIDTHS and `cell_bandwidths` has ≥ 2 values;
  FALSE ⇒ exactly 1 value; NULL ⇒ `ca_source` ∈ {NONE, DISPLAY_INFO_INDICATOR}.
- V5: `app_foreground`≠TRUE ⇒ `bitrate_source`=NONE and `estimated_bitrate_kbps` NULL.
- V6: `transport`=WIFI ⇒ `bitrate_source` ∈ {TIER3, NONE} and confidence ≠ HIGH.
- V7: `bitrate_source`=NONE ⇒ `estimated_bitrate_kbps` NULL and `bitrate_confidence` NULL.
  **OPEN ISSUE (OI-1)**: none of the six constitution reason codes describes "no estimate because
  Facebook is not in the foreground / no method available". Provisional code:
  PERMISSION_DENIED when the tester declined VPN and Usage access, otherwise
  DEVICE_DID_NOT_REPORT. A dedicated code (e.g. `NOT_APPLICABLE_STATE`) would need a constitution
  amendment; decision deferred to the requester (raised in /speckit-checklist).
- V8: `cdn_host` matches a host-name pattern (no scheme, path, port or query).
- V9: `est_cell_distance` NULL ⇔ `timing_advance` NULL.

## State transitions

- `SyncState`: PENDING → EXPORTED (after a successful SAF write of that session). UPLOADED/FAILED
  are never set in v1.
- Session: RUNNING (`ended_at` NULL) → ENDED with `end_reason` USER_STOP or
  FACEBOOK_BACKGROUND_30_MIN; a session found RUNNING on next app start after reboot or process
  death is closed with PROCESS_DIED at its last row's timestamp.
