# Feature Specification: FbRadioProbe – Facebook Radio & Playback Telemetry

**Feature Branch**: `001-fb-radio-telemetry`

**Created**: 2026-12-06

**Status**: Draft

**Input**: User description: "Build "FbRadioProbe": an Android app for field measurements on a normal,
non-rooted phone. While a tester uses the official Facebook app (especially Reels), FbRadioProbe
records time-stamped rows that combine location, cellular radio quality, an estimate of the video
data rate, and device context. It never modifies, hooks or automates Facebook. (Full description,
including the 44-field data dictionary, functional rules, edge cases, success criteria and out-of-
scope list, as given to /speckit-specify; reproduced normatively in the sections below.)"

**Why**: Researchers need to relate Facebook video experience to radio conditions without rooting
phones or modifying Facebook. They also need an honest record of which values could NOT be
measured and why.

**Users**:

- **Field tester** – starts/stops sessions on the phone and uses Facebook normally.
- **Analyst** – opens the exported CSV and availability report on a computer.

## Clarifications

### Session 2026-12-06

- Q: What exactly do `timestamp` and `segment_start_timestamp` mean? → A: `timestamp` = UTC epoch
  ms when the row was sampled; `segment_start_timestamp` = UTC epoch ms when the current watch
  segment started (reset when Facebook returns to the foreground or the Reels screen changes, if
  detectable).
- Q: What does `sync_state` mean and which values are allowed? → A: PENDING (default), EXPORTED
  after CSV export; UPLOADED and FAILED reserved for a future server and never set in v1.
- Q: What do the `bitrate_source` tiers mean and when is `bitrate_confidence` high? → A: tier1
  reserved and never emitted; tier2 = per-app (Facebook-only) traffic measurement; tier3 =
  device-wide counters; none = no estimate. Confidence is high only for tier2 with a steady
  window, Facebook in the foreground and a video host matched; otherwise low.
- Q: Are rows periodic or event-driven, and what is the default interval? → A: Periodic 1 s rows
  plus an extra row on cell change, network type change, or Facebook foreground/background change.
- Q: Which cell feeds `rsrp`, `rsrq`, `sinr`, `cell_id`, `pci` and `band` when both LTE and NR are
  reported? → A: The generic fields describe the registered primary cell (the LTE anchor in 5G
  NSA); `nr_*` fields describe the NR cell when the phone reports it.
- Q: When does a session start and end? → A: Starts when the tester taps Start; ends when the
  tester taps Stop or automatically after Facebook has been in the background for 30 minutes.
- Q: How does the app behave while connected to Wi-Fi? → A: Keep writing rows with `transport` =
  WIFI; cellular fields are recorded if the phone still reports them; video estimates are tier3
  at most with confidence low.
- Process note: the guide prescribes these 7 topics, which exceeds Spec Kit's default limit of 5
  questions; all 7 were recorded deliberately because the guide is the project's source of truth.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Start and stop a measurement session (Priority: P1)

The tester opens FbRadioProbe, is guided through one screen per required permission or special
access (each with a plain-language rationale and an explicit consent step), taps **Start**,
switches to Facebook and uses it normally, then returns and taps **Stop**. Every session has a
unique `session_id`, and every row records `app_foreground` so rows taken while Facebook was in
front can be filtered.

**Why this priority**: Without a session there is no data; this is the minimum viable product.

**Independent Test**: On a non-rooted phone, grant the guided permissions, start a session, use
Facebook for 2 minutes, stop it, and confirm that one session with a unique id exists and that its
rows show `app_foreground` = true only while Facebook was in front.

**Acceptance Scenarios**:

1. **Given** a fresh install, **When** the tester opens the app, **Then** each needed permission
   or special access is explained on its own screen before the system request appears, and the
   tester can decline any of them.
2. **Given** permissions are handled, **When** the tester taps Start, **Then** a new session with a
   new unique `session_id` begins and a persistent notification shows that recording is active.
3. **Given** a running session, **When** the tester switches to Facebook and back, **Then** rows
   taken while Facebook was in front have `app_foreground` = true and the others false.
4. **Given** a running session, **When** the tester taps Stop, **Then** recording ends and no
   further rows are added to that session.
5. **Given** the tester declined an optional access, **When** a session runs, **Then** the
   session still records, and the affected fields are NULL with reason `PERMISSION_DENIED`.

---

### User Story 2 - Record complete rows at a configurable interval (Priority: P1)

While a session runs, the app writes one row per sampling interval (default 1 s, configurable).
Each row contains every field of the data dictionary (below). Whenever a value is unavailable it
is NULL and the row's `null_reasons` names the reason.

**Why this priority**: The rows are the research output; completeness and honesty of each row is
the core value.

**Independent Test**: Run a 5-minute session, inspect the stored rows and confirm: about one row
per second; all 44 dictionary fields present in dictionary order; every NULL has a reason code;
no value is a placeholder 0 or a platform "unavailable" sentinel; the seven NOT COLLECTABLE fields
are NULL with `NOT_COLLECTABLE_NON_ROOT` in every row.

**Acceptance Scenarios**:

1. **Given** a running session with default settings, **When** 60 s pass, **Then** at least 57 rows
   exist for that session (95 %).
2. **Given** the tester sets the interval to 5 s, **When** a session runs for 60 s, **Then** about
   12 rows are recorded.
3. **Given** the phone does not report a radio value (e.g. CQI), **When** a row is recorded,
   **Then** that field is NULL with reason `DEVICE_DID_NOT_REPORT`, never 0.
4. **Given** any row, **When** it is inspected, **Then** `reel_number`, `reel_duration`,
   `current_quality_label`, `buffer_health_s`, `max_resolution`, `reel_url` and
   `playing_bitrate_kbps` are NULL with reason `NOT_COLLECTABLE_NON_ROOT`.
5. **Given** the phone reports two or more serving cells, **When** a row is recorded, **Then**
   `ca_flag` = TRUE, `ca_source` names the observation, and `cell_bandwidths` lists the reported
   bandwidths; any label or note reads "reported", never "active".

---

### User Story 3 - Estimate the video data rate while Facebook is in front (Priority: P2)

While Facebook is in the foreground, the app estimates the downlink data rate of Facebook's
traffic and records `estimated_bitrate_kbps` together with `bitrate_source` (which method produced
it) and `bitrate_confidence` (high/low). When Facebook is not in front, no estimate is produced.

**Why this priority**: The video-rate relation to radio quality is the research goal, but rows
without it are still useful, and it carries the highest technical risk.

**Independent Test**: Watch Reels for 3 minutes with the session running; confirm estimates appear
only in Facebook-foreground rows, every estimate has a source tier and a confidence, and
background rows have `bitrate_source` = none and an empty estimate.

**Acceptance Scenarios**:

1. **Given** Facebook is in front and the measurement method is available, **When** video plays,
   **Then** rows contain a non-empty `estimated_bitrate_kbps`, a `bitrate_source` other than
   none, and a `bitrate_confidence`.
2. **Given** Facebook is in the background, **When** a row is recorded, **Then**
   `estimated_bitrate_kbps` is NULL and `bitrate_source` = none.
3. **Given** the per-app measurement is unavailable (e.g. the tester declined it, or another VPN
   app is active), **When** Facebook is in front, **Then** a fallback estimate MAY be produced
   with `bitrate_confidence` = low, or none with a reason.
4. **Given** any estimate, **When** it is displayed or exported, **Then** it is labelled as a
   network data-rate estimate, not the player's bitrate.

---

### User Story 4 - Approximate watch time and identify the CDN host (Priority: P2)

The app records an approximate `watch_duration_s` and the `watch_duration_basis` that explains how
it was computed, and, where technically possible, the host name (`cdn_host`) from which Facebook's
video traffic arrives.

**Why this priority**: Adds context to the rate estimate; useful but not essential.

**Independent Test**: Watch Reels for 2 minutes, then leave Facebook; confirm `watch_duration_s`
grows only while Facebook is in front (or a Reels screen is detected), the basis is recorded, and
`cdn_host` holds a host name (never a full URL) or NULL with a reason.

**Acceptance Scenarios**:

1. **Given** Facebook is in front, **When** rows are recorded, **Then** `watch_duration_s` grows and
   `watch_duration_basis` says how it was computed.
2. **Given** video traffic is being measured and the server name is visible, **When** a row is
   recorded, **Then** `cdn_host` contains only a host name.
3. **Given** the server name is hidden or the measurement is off, **When** a row is recorded,
   **Then** `cdn_host` is NULL with a reason.

---

### User Story 5 - Export a session and its data-availability report (Priority: P3)

After a session, the tester exports it as a CSV file plus a data-availability report to a location
they choose. The report lists, for every dictionary field, its availability class and the share of
rows in which it was non-NULL, plus the most frequent null reason.

**Why this priority**: Analysts need the data off the phone, but recording must work first.

**Independent Test**: Export a finished session, open the CSV on a computer and confirm 44
dictionary columns in dictionary order plus the supporting columns; open the report and confirm
one line per field with class, non-NULL share and reason; confirm the session's rows now have
`sync_state` = EXPORTED.

**Acceptance Scenarios**:

1. **Given** a finished session, **When** the tester taps Export and picks a location, **Then** a
   CSV and a report are written there and nothing is sent off the device by the app.
2. **Given** the CSV, **When** opened, **Then** NULL values are empty cells and the `null_reasons`
   column explains each of them; no column is missing.
3. **Given** the report, **When** opened, **Then** each NOT COLLECTABLE field is listed as "not
   collectable on a non-rooted phone" with 0 % availability, and `ca_flag` is described as
   "reported multiple serving cells".

---

### User Story 6 - Live screen with per-field availability (Priority: P3)

During a session the tester can open a live screen that shows the current value of every
dictionary field and an indicator per field: available, NULL (with reason), or not collectable.

**Why this priority**: Helps the tester notice problems in the field; not needed for data.

**Independent Test**: Start a session, open the live screen and confirm all 44 fields are listed in
dictionary order, values refresh at the sampling interval, and NULL fields show their reason.

**Acceptance Scenarios**:

1. **Given** a running session, **When** the live screen is open, **Then** all 44 fields appear in
   dictionary order with an availability indicator.
2. **Given** a NOT COLLECTABLE field, **When** shown, **Then** it reads "not collectable on a
   non-rooted phone".

---

### Edge Cases

- **No SIM or airplane mode**: rows continue; operator and radio fields are NULL with reason
  `NO_SERVICE`; `transport` = NONE.
- **Wi-Fi connected**: rows continue; `transport` = WIFI; cellular fields are recorded if the phone
  still reports them; rate estimates are tier3 at most with `bitrate_confidence` = low.
- **Facebook in the background for 30 minutes**: the session ends automatically.
- **5G NSA (LTE + NR)**: the reported serving-cell bandwidths may mix LTE and NR cells, so
  `ca_flag` = TRUE means "multiple serving cells reported" and cannot separate carrier aggregation
  from LTE–NR dual connectivity; the report states this.
- **Reported bandwidths lag or stick**: the phone may keep reporting a larger set of serving cells
  for a while after a carrier is dropped; this is a known limitation measured in spike S2 and
  stated in the report, not corrected by the app.
- **Dual SIM**: radio fields describe the subscription used for mobile data.
- **Permission revoked mid-session**: the session keeps running; affected fields become NULL with
  `PERMISSION_DENIED` from that row on; the live screen shows a warning.
- **Approximate location only**: `lat`/`lon` are recorded; cell identity fields may be NULL with
  `PERMISSION_LIMITED`.
- **Facebook Lite instead of Facebook**: treated the same as Facebook for foreground and rate
  measurement.
- **Phone reboot**: the running session ends at the last stored row; no data already stored is
  lost; a new session is needed after reboot.
- **Another VPN app already active**: the per-app rate measurement is unavailable; the app falls
  back or records none, and tells the tester why.
- **Battery saver**: recording continues; if the platform delays sampling, gaps are visible as
  missing rows, not filled with invented rows.
- **NR (5G) not reported**: `nr_*` fields are NULL with `NOT_APPLICABLE_RAT` or
  `DEVICE_DID_NOT_REPORT`.

## Requirements *(mandatory)*

### Functional Requirements

**Sessions and consent**

- **FR-001**: The app MUST show a rationale screen and obtain explicit in-app consent before each
  permission or special-access request, and MUST allow the tester to decline any of them.
- **FR-002**: The tester MUST be able to start and stop a session; each session MUST have a unique
  `session_id`.
- **FR-003**: While a session runs, the app MUST keep recording when Facebook is in the
  foreground, and MUST show a persistent notification that recording is active.
- **FR-003a**: A session MUST end when the tester taps Stop, or automatically once Facebook has been
  in the background for 30 consecutive minutes.

**Rows and the data dictionary**

- **FR-004**: The app MUST record periodic rows at a configurable interval (default 1 s), plus one
  extra row immediately on a serving-cell change, a network-type change, or a Facebook
  foreground/background change.
- **FR-004a**: `timestamp` MUST be the UTC epoch milliseconds when the row was sampled;
  `segment_start_timestamp` MUST be the UTC epoch milliseconds when the current watch segment
  started, reset when Facebook returns to the foreground or (if detectable) the Reels screen
  changes.
- **FR-004b**: The generic radio fields (`rsrp`, `rsrq`, `sinr`, `cqi`, `rssi`, `timing_advance`,
  `cell_id`, `pci`, `band`, `frequency`) MUST describe the registered primary cell (the LTE anchor
  in 5G NSA); `nr_*` fields MUST describe the NR cell when the phone reports one.
- **FR-005**: Every row MUST contain all 44 dictionary fields plus the supporting fields; no column
  is ever omitted.
- **FR-006**: All 44 dictionary fields MUST appear in the live screen, the stored rows and the CSV,
  in dictionary order.
- **FR-007**: A value that is unavailable MUST be NULL with exactly one reason code from
  `NOT_COLLECTABLE_NON_ROOT`, `PERMISSION_DENIED`, `PERMISSION_LIMITED`,
  `DEVICE_DID_NOT_REPORT`, `NOT_APPLICABLE_RAT`, `NO_SERVICE`, `NOT_APPLICABLE_STATE` (a
  precondition is not met, e.g. Facebook not in the foreground), recorded in `null_reasons`.
- **FR-008**: Sentinel or unknown values reported by the phone MUST become NULL, never 0.
- **FR-009**: The seven NOT COLLECTABLE fields MUST always be NULL with reason
  `NOT_COLLECTABLE_NON_ROOT`, and the UI and export MUST say they are not collectable on a
  non-rooted phone.
- **FR-010**: Every DERIVED OR ESTIMATED value MUST be labelled as derived/estimated wherever it is
  shown or exported, and the estimate fields MUST carry a source and a confidence.

**Carrier aggregation**

- **FR-011**: `ca_flag` MUST be TRUE only when the phone reports two or more serving cells, FALSE
  when it reports exactly one, and NULL when it reports none.
- **FR-012**: A network-type display indicator alone MUST NOT set `ca_flag` to TRUE; it MAY only set
  `ca_source` = DISPLAY_INFO_INDICATOR with `ca_flag` NULL.
- **FR-013**: UI text, CSV headers/notes and documentation MUST say carrier aggregation is
  "reported", never "active".

**Video data rate, watch time, CDN host**

- **FR-014**: When Facebook is not in the foreground, no video-rate estimate MUST be produced
  (`bitrate_source` = none, `estimated_bitrate_kbps` NULL).
- **FR-015**: Every non-NULL `estimated_bitrate_kbps` MUST have a `bitrate_source` and a
  `bitrate_confidence`.
- **FR-015a**: `bitrate_source` values: tier1 = value read from the player (reserved, MUST never be
  emitted); tier2 = per-app measurement of Facebook's traffic; tier3 = device-wide counters while
  Facebook is in the foreground; none = no estimate.
- **FR-015b**: `bitrate_confidence` MUST be high only when the source is tier2, the measurement
  window is steady, Facebook is in the foreground and the traffic is matched to a video host;
  in every other case it MUST be low.
- **FR-015c**: While on Wi-Fi, estimates MUST be at most tier3 with confidence low.
- **FR-016**: `cdn_host` MUST contain a host name only, never a full URL or path.
- **FR-017**: `watch_duration_s` MUST be accompanied by `watch_duration_basis`.
- **FR-018**: The app MUST NOT store the content of Facebook traffic; only byte counts and host
  names MAY be stored.

**Location and permissions**

- **FR-019**: With only approximate location permission, `lat`/`lon` MUST be recorded and cell
  identity fields MAY be NULL with reason `PERMISSION_LIMITED`.
- **FR-020**: If a permission is revoked mid-session, the session MUST continue and affected
  fields MUST become NULL with `PERMISSION_DENIED`.

**Export and display**

- **FR-021**: The tester MUST be able to export a session as a CSV file and a data-availability
  report to a location they choose; the app MUST NOT send data off the device by itself.
- **FR-022**: The availability report MUST list, per dictionary field, its class, the share of
  non-NULL rows and the most frequent null reason.
- **FR-023**: `sync_state` MUST be PENDING when a row is stored and MUST become EXPORTED after a
  successful export of that row; UPLOADED and FAILED are reserved for a future server and MUST NOT
  be set in v1.
- **FR-024**: The live screen MUST show the current value and an availability indicator for every
  dictionary field.

**Privacy and constraints**

- **FR-025**: The app MUST NOT read Facebook content (posts, messages, names, other users' data),
  MUST NOT modify, hook or automate Facebook, and MUST collect only dictionary and supporting
  fields.
- **FR-026**: The app MUST install and run on an unmodified, non-rooted phone without any
  privileged or computer-granted permission.
- **FR-027**: The app MUST NOT include advertising or analytics components.
- **FR-028**: Data MUST be kept on the phone until the tester deletes it; the tester MUST be able
  to delete a single finished session (with confirmation) and all sessions at once. Uninstalling
  the app removes all data.

### Data Dictionary *(normative – 44 fields)*

Column names are snake_case versions of the requester's names; original names are in [brackets].
"Dictionary order" is the order of the # column.

| # | Field [original name] | Class | Meaning / rule |
|---|---|---|---|
| 1 | `timestamp` [timestamp, Current Timestamp] | DIRECT | UTC epoch ms when the row was sampled (FR-004a). |
| 2 | `segment_start_timestamp` [Timestamp] | DIRECT | UTC epoch ms when the current watch segment started (FR-004a). |
| 3 | `lat` | DIRECT | Latitude; NULL without location permission or fix. |
| 4 | `lon` | DIRECT | Longitude; as `lat`. |
| 5 | `reel_number` [Reel #] | NOT COLLECTABLE | Always NULL, `NOT_COLLECTABLE_NON_ROOT`. |
| 6 | `reel_duration` [Reel Duration] | NOT COLLECTABLE | Always NULL, `NOT_COLLECTABLE_NON_ROOT`. |
| 7 | `watch_duration_s` [Watch Duration (s)] | DERIVED OR ESTIMATED | Approximate; basis in `watch_duration_basis`. |
| 8 | `current_quality_label` [Current Quality Label] | NOT COLLECTABLE | Always NULL, `NOT_COLLECTABLE_NON_ROOT`. |
| 9 | `buffer_health_s` [Buffer Health (s)] | NOT COLLECTABLE | Always NULL, `NOT_COLLECTABLE_NON_ROOT`. |
| 10 | `max_resolution` [Max Resolution] | NOT COLLECTABLE | Always NULL, `NOT_COLLECTABLE_NON_ROOT`. |
| 11 | `reel_url` [Reel URL] | NOT COLLECTABLE | Always NULL, `NOT_COLLECTABLE_NON_ROOT`. |
| 12 | `cdn_host` [CDN URL] | DERIVED OR ESTIMATED | Host name only; the full CDN URL cannot be collected. |
| 13 | `playing_bitrate_kbps` [Playing Bitrate (kbps)] | NOT COLLECTABLE | Always NULL, `NOT_COLLECTABLE_NON_ROOT`. |
| 14 | `estimated_bitrate_kbps` | DERIVED OR ESTIMATED | Network data-rate estimate, not the player's bitrate; may be empty. |
| 15 | `bitrate_source` | GENERATED | tier1 (reserved, never emitted) / tier2 / tier3 / none (FR-015a). |
| 16 | `bitrate_confidence` | GENERATED | high / low by the rules in FR-015b. |
| 17 | `operator` | DIRECT | Network operator name/code. |
| 18 | `network_type` [Connection Type] | DIRECT | Radio access technology of the data connection. |
| 19 | `rsrp` [RSRP] | DEVICE-DEPENDENT | Reference signal received power (dBm). |
| 20 | `rsrq` [RSRQ] | DEVICE-DEPENDENT | Reference signal received quality (dB). |
| 21 | `sinr` [SINR] | DEVICE-DEPENDENT | Signal-to-interference-plus-noise ratio (dB). |
| 22 | `cqi` [CQI] | DEVICE-DEPENDENT | Channel quality indicator. |
| 23 | `signal_level` [Signal Level] | DIRECT | Coarse 0–4 bars. |
| 24 | `timing_advance` [Timing Advance] | DEVICE-DEPENDENT | Timing advance (LTE). |
| 25 | `est_cell_distance` [Est. Cell Distance] | DERIVED OR ESTIMATED | Distance estimate from timing advance; labelled estimate. |
| 26 | `rssi` [RSSI] | DEVICE-DEPENDENT | Received signal strength (dBm). |
| 27 | `cell_id` | DEVICE-DEPENDENT | Serving cell identity. |
| 28 | `pci` [PCI] | DEVICE-DEPENDENT | Physical cell id. |
| 29 | `band` | DEVICE-DEPENDENT | Operating band(s). |
| 30 | `frequency` [Frequency] | DEVICE-DEPENDENT | Channel number and its frequency in MHz. |
| 31 | `ca_flag` [Carrier Aggregation] | DERIVED OR ESTIMATED | "Reported as multiple serving cells", never "active" (FR-011–FR-013). |
| 32 | `ca_source` | GENERATED | SERVICE_STATE_BANDWIDTHS / DISPLAY_INFO_INDICATOR / NONE. |
| 33 | `cell_bandwidths` [ca_detail, Cell Bandwidths] | DEVICE-DEPENDENT | Reported serving-cell bandwidths (kHz); may be empty. |
| 34 | `nr_rsrp` [NR-RSRP] | DEVICE-DEPENDENT | 5G NR RSRP (dBm). |
| 35 | `nr_rsrq` [NR-RSRQ] | DEVICE-DEPENDENT | 5G NR RSRQ (dB). |
| 36 | `nr_sinr` [NR-SINR] | DEVICE-DEPENDENT | 5G NR SINR (dB). |
| 37 | `nr_pci` [NR-PCI] | DEVICE-DEPENDENT | 5G NR physical cell id. |
| 38 | `nr_frequency` [NR-Frequency] | DEVICE-DEPENDENT | 5G NR channel number and frequency in MHz. |
| 39 | `app_foreground` | DIRECT | Facebook (or Facebook Lite) is in the foreground. |
| 40 | `session_id` | GENERATED | Unique id per session. |
| 41 | `device_model` | DIRECT | Manufacturer and model. |
| 42 | `os_version` | DIRECT | Android release and API level. |
| 43 | `battery_pct` | DIRECT | Battery level (%). |
| 44 | `sync_state` | GENERATED | PENDING / EXPORTED (UPLOADED / FAILED reserved) (FR-023). |

Class totals: DIRECT 11, GENERATED 5, DEVICE-DEPENDENT 16, DERIVED OR ESTIMATED 5,
NOT COLLECTABLE 7 = 44.

**Supporting fields** (present in every row and the CSV after the 44 dictionary fields):
`transport` (CELLULAR / WIFI / NONE); `null_reasons` (per-field reason codes);
`watch_duration_basis`; `schema_version`; `earfcn` and `nrarfcn` (the raw channel numbers behind
`frequency` and `nr_frequency`, kept so the MHz values can be re-derived).

### Key Entities

- **Session**: one recording period; has `session_id`, start and end time, device description,
  and settings used (sampling interval).
- **Measurement row**: one sample within a session; holds the 44 dictionary fields and the 6
  supporting fields.
- **Null reason**: a per-field code from the fixed list in FR-007 explaining a NULL value.
- **Data-availability report**: per-session summary; one entry per dictionary field with class,
  non-NULL share and most frequent null reason.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: On two different non-rooted phones, a 10-minute Facebook session yields at least
  95 % of the expected rows (≥ 570 rows at the default 1 s interval).
- **SC-002**: No row holds a fabricated value; 100 % of NULL values have a reason code.
- **SC-003**: The data-availability report lists, per field, the share of non-NULL rows, and its
  figures match a recount of the CSV exactly.
- **SC-004**: Facebook video keeps playing normally with the app running: over the same 10 minutes
  of Reels, the number of visible playback stalls with the app running exceeds the number without
  the app by at most 1.
- **SC-008**: Battery impact is measured and reported: the battery percentage drop per 10 minutes
  of Reels with and without the app is recorded in the validation notes for each test phone.
- **SC-005**: The app installs and runs with no root, no computer-granted privileged permission
  and no modified Facebook.
- **SC-006**: The word "active" never describes carrier aggregation in the UI, CSV or report
  (0 occurrences).
- **SC-007**: A tester can go from first launch to a running session in under 3 minutes using only
  the in-app guidance.

## Assumptions

- The tester uses a physical, non-rooted Android 12 or newer phone with a SIM and mobile data;
  emulators are not valid test devices.
- The official Facebook app (and optionally Facebook Lite) is installed and logged in to a test
  account.
- Only one VPN-type app can be active on the phone at a time; the tester accepts the system VPN
  dialog if they want the per-app rate measurement.
- Data retention: data stays on the phone until the tester deletes it or uninstalls the app
  (FR-028).
- Before field use, the research team reviews Meta's terms of service, its institution's ethics
  rules and the applicable data-protection law; only the tester's own phone telemetry is
  collected.

## Out of Scope

- Rooted phones; modifying, hooking or automating Facebook.
- Reading Facebook content or other users' data; reading the content of network traffic.
- iOS.
- Any server back end (v1 is export only).
