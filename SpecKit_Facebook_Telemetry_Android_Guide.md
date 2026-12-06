# Collecting Facebook Network and Radio Telemetry on a Non-Rooted Android Phone

**Facebook radio & playback telemetry on a non-rooted Android phone - Spec Kit guide (Java)**

A step-by-step guide to building the app in Java with GitHub Spec Kit, with the exact commands and prompts, and an honest statement of what can and cannot be collected.

*Prepared December 3, 2026.*

---

## 0. How an AI agent / Spec Kit should use this file

> This section was added during the PDF-to-Markdown conversion. All other sections reproduce the original guide.

- This file is the **source of truth** for the project "FbRadioProbe" (Java Android app, non-rooted phones only).
- Section 3 (the 44-field availability matrix) is the truth source from which every Spec Kit prompt in Section 7 is built. Read it before writing or acting on any prompt.
- The workflow order is: **constitution, specify, clarify, plan, checklist, tasks, analyze, implement.** Commit to Git after every step. Do not move on until the review checkpoint of a step is satisfied.
- The prompts in Section 7 are meant to be pasted into the AI coding agent **exactly as written**, one at a time, in order. Each prompt block is a single message (line breaks inside the blocks exist only for readability).
- Hard rules that apply to every step (from the constitution): non-root only; no hidden APIs; no privileged permissions (`READ_PRECISE_PHONE_STATE`, `READ_PRIVILEGED_PHONE_STATE`, `MODIFY_PHONE_STATE`, signature-level); never fabricate values (NULL + reason code); never call carrier aggregation "active" (only "reported"); never claim to collect any NOT COLLECTABLE field.
- Never invent spike or test evidence. Real logs come from the human tester's physical phone.

---

## 1. At a glance

Your diagram and three lists name **52 fields**. After merging **8 duplicates** they become **44 unique fields**. On a normal, non-rooted phone they split as follows (full table in Section 3):

| Class | Count | Meaning |
|---|---|---|
| DIRECT | 11 | Public Android API returns the value reliably (given permissions). |
| GENERATED | 5 | Metadata the app creates itself (session_id, sync_state, ca_source, bitrate_source, bitrate_confidence). |
| DEVICE-DEPENDENT | 16 | Public API exists, but many phones/networks return nothing; stored as NULL with a reason. |
| DERIVED / ESTIMATED | 5 | Computed or inferred (watch time, CDN host, bitrate estimate, cell distance, CA flag). Not direct measurements. |
| NOT COLLECTABLE | 7 | Reel #, Reel Duration, Current Quality Label, Buffer Health, Max Resolution, Reel URL, Playing Bitrate. |

**Bottom line.** Radio, location and device parameters are collectable (some only on some phones). Everything that lives inside Facebook's video player is not collectable without root, code injection or Facebook's cooperation. The app can only offer a network data-rate estimate, the CDN host name and an approximate watch time.

**Carrier aggregation (your requirement 6).** The app can detect only that the phone reports multiple serving cells (configured/serving as reported by the modem). It cannot prove CA is active. Details in Section 4.

- **Largest engineering risk:** the video-rate estimate needs a local VPN service that forwards all Facebook traffic (Section 5).
- **Mandatory user actions on the phone:** Location, Phone, Notifications, Usage access, VPN consent; Accessibility is optional.
- **Test on a physical phone with a SIM.** Emulators cannot give real radio data and Facebook behaves differently on them.

---

## 2. Inputs recap, correction and open definitions

**Correction.** In an earlier message I said the diagram contains 28 fields. The correct count is **23** (3 + 8 + 3 + 3 + 6). The three lists contain 5 + 6 + 18 = **29** names. Total 23 + 29 = **52** names.

| Source | Fields |
|---|---|
| Diagram: WHEN AND WHERE (3) | timestamp, lat, lon |
| Diagram: NETWORK (8) | operator, network_type, rsrp, rsrq, sinr, cell_id, pci, band |
| Diagram: AGGREGATION (3) | ca_flag, ca_source, ca_detail (may be empty) |
| Diagram: VIDEO RATE (3) | estimated_bitrate_kbps (may be empty); bitrate_source: tier1 / tier2 / tier3 / none; bitrate_confidence: high / low |
| Diagram: CONTEXT (6) | app_foreground, session_id, device_model, os_version, battery_pct, sync_state |
| List 1 (5) | Reel #, Timestamp, Current Timestamp, Reel Duration, Watch Duration (s) |
| List 2 (6) | Current Quality Label, Buffer Health (s), Max Resolution, Reel URL, CDN URL, Playing Bitrate (kbps) |
| List 3 (18) | Connection Type, RSRP, RSRQ, SINR, CQI, Signal Level, Timing Advance, Est. Cell Distance, RSSI, PCI, Frequency, Carrier Aggregation, Cell Bandwidths, NR-RSRP, NR-RSRQ, NR-SINR, NR-PCI, NR-Frequency |

**The 8 merged duplicates:**

- timestamp = Current Timestamp
- network_type = Connection Type
- rsrp = RSRP
- rsrq = RSRQ
- sinr = SINR
- pci = PCI
- ca_flag = Carrier Aggregation
- ca_detail = Cell Bandwidths

Related but kept separate: `band` vs `Frequency`, and `estimated_bitrate_kbps` vs `Playing Bitrate (kbps)`.

### Definitions your inputs do not give (this guide proposes defaults; please confirm)

- **Timestamp vs Current Timestamp.** Assumed: Current Timestamp = time the row was sampled; Timestamp = start of the current watch segment.
- **sync_state.** Assumed: upload/export status of the row (PENDING, EXPORTED; UPLOADED/FAILED reserved for a future server).
- **bitrate_source tiers.** The diagram lists tier1/tier2/tier3/none but not their meaning. Proposed: tier1 = value read from the player (impossible without root, so never emitted); tier2 = per-flow VPN measurement of Facebook traffic; tier3 = device-wide counters; none = no estimate.
- **Generic rsrp/rsrq/sinr in the diagram vs NR-\* in the list.** Assumed: the generic fields describe the LTE/primary registered cell and NR-\* describe the 5G NR cell when the phone reports one.

---

## 3. Parameter availability matrix (all 44 fields)

Read this table before writing any prompt: it is the truth source that the Spec Kit prompts below are built from. API names are the public Android SDK classes; confirm exact permission and API level in the spikes (Section 7, Step 4).

| # | Field (your name) | Class | How to get it in Java, non-rooted | Limits / null reasons |
|---|---|---|---|---|
| 1 | timestamp [= Current Timestamp] | DIRECT | `System.currentTimeMillis()` (UTC epoch ms) plus `SystemClock.elapsedRealtimeNanos()` for ordering. | Phone clock can be wrong or changed by the user; store both values. |
| 2 | Timestamp (list 1) - stored as segment_start_timestamp | DIRECT | Same clock. Meaning assumed: start of the current watch/segment window. | Definition not given in your inputs; confirm in /speckit.clarify. |
| 3 | lat | DIRECT | `FusedLocationProviderClient` (Play services) or `LocationManager`. | Needs location permission and a fix; NULL otherwise. Indoors accuracy is poor. |
| 4 | lon | DIRECT | Same as lat. | Same as lat. |
| 5 | Reel # | NOT COLLECTABLE | None. Facebook does not expose which reel is playing. | A swipe counter built from Accessibility events would be a guess, not "Reel #"; do not label it so. |
| 6 | Reel Duration | NOT COLLECTABLE | None. Lives inside Facebook's player; media is encrypted in transit. | Always NULL, reason NOT_COLLECTABLE_NON_ROOT. |
| 7 | Watch Duration (s) | DERIVED / ESTIMATED | Time Facebook is in the foreground (`UsageStatsManager`) and, only if spike S5 succeeds, a Reels screen is visible (`AccessibilityService`). | Cannot see pause, mute or in-app paging. Record how it was computed in watch_duration_basis. |
| 8 | Current Quality Label | NOT COLLECTABLE | None. Player state inside the Facebook process. | Always NULL. |
| 9 | Buffer Health (s) | NOT COLLECTABLE | None. Player internal. | Traffic-burst patterns are not buffer health; never present them as such. |
| 10 | Max Resolution | NOT COLLECTABLE | None. Only known to the player / encrypted manifest. | Always NULL. |
| 11 | Reel URL | NOT COLLECTABLE | None. Requests are HTTPS inside the app; Accessibility does not expose it. | Always NULL. |
| 12 | CDN URL - stored as cdn_host | DERIVED / ESTIMATED | Host name only, from the TLS SNI / DNS name seen by the local `VpnService`. | The full URL cannot be collected (TLS). NULL if the VPN is off, or SNI is hidden (QUIC/ECH). |
| 13 | Playing Bitrate (kbps) | NOT COLLECTABLE | None. The player's chosen rendition bitrate is internal. | Network throughput (row 14) is a different quantity. |
| 14 | estimated_bitrate_kbps | DERIVED / ESTIMATED | tier2: per-flow downlink bytes per window via `VpnService` limited to Facebook. tier3: device-wide `TrafficStats`/`NetworkStats` deltas. | A data-rate proxy, not the encoded bitrate; adaptive-streaming bursts distort short windows; may be empty. |
| 15 | bitrate_source | GENERATED | Set by the app: tier1 / tier2 / tier3 / none. | tier1 (direct player value) is reserved and is never emitted on a non-rooted phone. |
| 16 | bitrate_confidence | GENERATED | Set by the app: high / low by explicit rules. | high only for tier2, steady window, Facebook in foreground, video host matched. |
| 17 | operator | DIRECT | `TelephonyManager.getNetworkOperatorName()` / `getNetworkOperator()`. | Empty with no service; on dual-SIM use the subscription-specific `TelephonyManager`. |
| 18 | network_type [= Connection Type] | DIRECT | `TelephonyManager.getDataNetworkType()`; `TelephonyDisplayInfo` for 5G NSA / advanced indicators; `ConnectivityManager` for Wi-Fi vs cellular. | Needs READ_PHONE_STATE (verify per API level). |
| 19 | rsrp [= RSRP] | DEVICE-DEPENDENT | `CellSignalStrengthLte.getRsrp()` (dBm) of the registered cell. | `CellInfo.UNAVAILABLE` becomes NULL. LTE only (NR in row 34). |
| 20 | rsrq [= RSRQ] | DEVICE-DEPENDENT | `CellSignalStrengthLte.getRsrq()` (dB). | As row 19. |
| 21 | sinr [= SINR] | DEVICE-DEPENDENT | `CellSignalStrengthLte.getRssnr()` (dB). | Many phones return UNAVAILABLE. |
| 22 | CQI | DEVICE-DEPENDENT | `CellSignalStrengthLte.getCqi()`. | Frequently UNAVAILABLE on many phones. |
| 23 | Signal Level | DIRECT | `CellSignalStrength.getLevel()` / `SignalStrength.getLevel()` (0-4). | Coarse, OEM-mapped scale. |
| 24 | Timing Advance | DEVICE-DEPENDENT | `CellSignalStrengthLte.getTimingAdvance()`. | LTE only; often UNAVAILABLE. |
| 25 | Est. Cell Distance | DERIVED / ESTIMATED | Timing advance x about 78 m (LTE: one TA step is 16 Ts, roughly 78.1 m). | Only when TA exists; coarse (multipath, indoor); label as estimate. |
| 26 | RSSI | DEVICE-DEPENDENT | `CellSignalStrengthLte.getRssi()` (API 29+). | Often UNAVAILABLE. |
| 27 | cell_id | DEVICE-DEPENDENT | `CellIdentityLte.getCi()` / `CellIdentityNr.getNci()` of the registered cell. | Needs fine location; UNAVAILABLE becomes NULL. |
| 28 | pci [= PCI] | DEVICE-DEPENDENT | `CellIdentityLte.getPci()`. | As row 27. |
| 29 | band | DEVICE-DEPENDENT | `CellIdentityLte.getBands()` / `CellIdentityNr.getBands()` (API 30+); fallback: EARFCN-to-band table. | Array may hold several bands or be empty. |
| 30 | Frequency | DEVICE-DEPENDENT | `CellIdentityLte.getEarfcn()`; convert to MHz with the 3GPP TS 36.101 table. | Store the raw EARFCN and the derived MHz. |
| 31 | ca_flag [= Carrier Aggregation] | DERIVED / ESTIMATED | `ServiceState.getCellBandwidths().length > 1` (public, API 28). | Reported, not verified active. See Section 4. |
| 32 | ca_source | GENERATED | Set by the app: SERVICE_STATE_BANDWIDTHS / DISPLAY_INFO_INDICATOR / NONE. | - |
| 33 | ca_detail [= Cell Bandwidths] | DEVICE-DEPENDENT | `ServiceState.getCellBandwidths()` (kHz list); `CellIdentityLte.getBandwidth()` for the primary cell. | Empty array is common (your diagram already says "may be empty"). |
| 34 | NR-RSRP | DEVICE-DEPENDENT | `CellSignalStrengthNr.getSsRsrp()` (API 29+). | Only when the phone reports a `CellInfoNr` (5G SA, or NSA on phones that expose it). |
| 35 | NR-RSRQ | DEVICE-DEPENDENT | `CellSignalStrengthNr.getSsRsrq()`. | As row 34. |
| 36 | NR-SINR | DEVICE-DEPENDENT | `CellSignalStrengthNr.getSsSinr()`. | As row 34. |
| 37 | NR-PCI | DEVICE-DEPENDENT | `CellIdentityNr.getPci()`. | As row 34. |
| 38 | NR-Frequency | DEVICE-DEPENDENT | `CellIdentityNr.getNrarfcn()`; convert with the 3GPP TS 38.104 formula. | Store raw NRARFCN and derived MHz. |
| 39 | app_foreground | DIRECT | `UsageStatsManager.queryEvents()` (ACTIVITY_RESUMED / ACTIVITY_PAUSED) for `com.facebook.katana` and `com.facebook.lite`. | Needs Usage access, a special permission the user enables in Settings. |
| 40 | session_id | GENERATED | UUID generated by the app per session. | - |
| 41 | device_model | DIRECT | `Build.MANUFACTURER` + `Build.MODEL`. | - |
| 42 | os_version | DIRECT | `Build.VERSION.RELEASE` + `Build.VERSION.SDK_INT`. | - |
| 43 | battery_pct | DIRECT | `BatteryManager.BATTERY_PROPERTY_CAPACITY` or `ACTION_BATTERY_CHANGED`. | No permission needed. |
| 44 | sync_state | GENERATED | App-owned row status: PENDING / EXPORTED (UPLOADED / FAILED reserved). | Meaning assumed; not defined in your diagram. |

---

## 4. Carrier aggregation: active, or only configured?

There are three different things people mean by "CA is on":

1. **Configured / capable** - the network registered the phone for CA.
2. **Reported as serving** - the modem reports two or more serving cells at the same time.
3. **Verified active** - a secondary carrier is activated and data is actually scheduled on it right now.

**Verdict for a non-rooted Java app: level 2 at best.** The app can detect that the phone reports multiple serving cells. It cannot verify level 3 (truly active). Name the field, the UI text and the CSV header accordingly: **"reported", never "active".**

### What I verified (Android reference and AOSP source)

- The only public carrier-aggregation signal is `ServiceState.getCellBandwidths()` (API 28): "cell bandwidths (kHz) for the current serving cells".
- In AOSP, `ServiceState.isUsingCarrierAggregation()` is hidden (`@hide`) and itself returns true when that array has more than one entry, or when the registration info says CA is set. AOSP documents that registration flag as whether the network "has configured carrier aggregation". So there is no richer public signal than the bandwidth list.
- The per-cell view (primary vs secondary serving cell, `PhysicalChannelConfig`) is delivered by `TelephonyCallback.PhysicalChannelConfigListener`, which requires `READ_PRECISE_PHONE_STATE` or carrier privileges. A normal app cannot hold either.

### Caveats you must keep in the spec

- AOSP's `RatRatcheter` keeps the larger aggregate bandwidth array in some situations, so the list may lag or stay high after a carrier is dropped (my inference from the AOSP logic; confirm in spike S2). OEMs may change this behaviour.
- Many phones return an empty array. **Empty means unknown, not "no CA".**
- In 5G NSA the array may mix LTE and NR cells, so CA cannot be separated from dual connectivity (EN-DC).
- Even a privileged per-cell view would show serving cells, not whether a secondary carrier is currently activated and scheduled.

### Rules the app must implement

| Observation | ca_flag | ca_source | ca_detail |
|---|---|---|---|
| `getCellBandwidths()` has 2 or more entries | TRUE (reported) | SERVICE_STATE_BANDWIDTHS | bandwidth list in kHz |
| Exactly 1 entry | FALSE (reported single cell) | SERVICE_STATE_BANDWIDTHS | one value |
| Empty array or no ServiceState | NULL (unknown) | NONE | empty |
| Only a display indicator such as LTE_ADVANCED_PRO (`TelephonyDisplayInfo`) | NULL (never set TRUE by itself) | DISPLAY_INFO_INDICATOR | empty |

To validate, compare the app's log with `adb shell dumpsys telephony.registry` on a PC (Section 8). That is a developer cross-check only; the app itself never needs adb.

---

## 5. Video data rate: what is realistic

- **Bitrate vs throughput.** Playing bitrate is a player decision. A network app can see bytes arriving, which approximates it only over steady windows. Adaptive streaming downloads in bursts, so short windows reflect link speed, not video bitrate. Default window: 5 s smoothed; always label as an estimate.
- **Per-app counters are closed.** `TrafficStats` returns UNSUPPORTED for other apps' UIDs (verified in the Android reference). `NetworkStatsManager` exposes historical buckets with Usage access; check in spike S4 whether its granularity is usable. Neither gives reliable per-second Facebook throughput.
- **Therefore tier2** uses a local `VpnService` restricted to the Facebook package with `addAllowedApplication()`. The app counts bytes per flow and reads the TLS server name for cdn_host. It sees only encrypted bytes and must not store payloads.
- **VPN costs you must accept:**
  - the app must forward every Facebook packet (TCP, UDP, DNS, and QUIC) or Facebook loses connectivity;
  - only one VPN can be active at a time (a user's own VPN conflicts);
  - the user must approve the VPN dialog;
  - the VPN adds overhead and can change Facebook's behaviour;
  - QUIC may hide the server name.
  - Reusing an open-source packet forwarder saves months, but check its license first.
- **tier3 fallback** (device-wide counters while Facebook is foreground) is cheap but contaminated by other apps, so its confidence is always low.

**Terms and ethics.** Reading only your own phone's telemetry is different from scraping content, but review Meta's terms, your institution's ethics rules and the data-protection law that applies to you. Never collect posts, messages, names or other people's data.

---

## 6. Prerequisites and one-time setup

| Item | Requirement |
|---|---|
| Test phone | Physical, non-rooted Android 12+ (API 31+) phone with SIM and mobile data; official Facebook app installed and a test account logged in. Use two phones from different manufacturers if possible (spike S1). |
| PC tools | Git, Python (Spec Kit documents the minimum; 3.11+ at the time of writing, confirm on its README), uv, JDK 17, Android Studio with SDK platform-tools (adb). |
| AI coding agent | Spec Kit does not write code itself; it installs slash commands into an AI coding agent (for example Claude Code, GitHub Copilot, Gemini CLI, Cursor, Codex). Install your chosen agent from its vendor's instructions and sign in. |
| Phone settings | Developer options and USB debugging enabled; USB cable; Facebook logged in. |

### 6.1 Install uv and the Specify CLI

**COMMAND (run in a terminal)**

```bash
# macOS / Linux
curl -LsSf https://astral.sh/uv/install.sh | sh
# Windows (PowerShell)
powershell -ExecutionPolicy ByPass -c "irm https://astral.sh/uv/install.ps1 | iex"
# Check the tools
git --version
python --version
java -version
adb --version
```

**COMMAND (run in a terminal)**

```bash
# Install Spec Kit's CLI, pinned to a release tag.
# Replace vX.Y.Z with the latest tag from https://github.com/github/spec-kit/releases
uv tool install specify-cli --from git+https://github.com/github/spec-kit.git@vX.Y.Z
specify --version
specify check
specify integration list # shows the agent names your version supports
```

> **Version note.** Spec Kit changes quickly. Current documentation selects the agent with `--integration` (older versions used `--ai`). Run `specify init --help` and follow what your installed version prints.

### 6.2 Create the Android project, then add Spec Kit

1. Android Studio: New Project, template **Empty Views Activity**, Language **Java**, Minimum SDK **API 31**, name **FbRadioProbe**, package **com.example.fbradioprobe**.
2. Open a terminal in the project folder and run the commands below. Replace `claude` with your agent's name from `specify integration list`.

**COMMAND (run in a terminal)**

```bash
cd path/to/FbRadioProbe
git init
git add -A
git commit -m "Initial Android Studio project"
specify init --here --force --integration claude
git add -A
git commit -m "Add Spec Kit scaffolding"
```

**Expected result:** a `.specify/` folder (templates, scripts, `memory/constitution.md`) and your agent's command/skill folder. Start your agent from this folder and type `/speckit`; the commands below must appear in the list.

> **Command spelling.** This guide writes `/speckit.specify`. Some agents show the same commands as `/speckit-specify` (skills mode) and Codex uses `$speckit-specify`. Use the spelling your agent's autocomplete shows; the prompt text after it is identical.

---

## 7. The Spec Kit workflow, step by step

**Order: constitution, specify, clarify, plan, checklist, tasks, analyze, implement.** Commit to Git after every step. Do not move on until the review checkpoint of a step is satisfied. Paste each prompt exactly; the agent may add questions, answer them as instructed. Line breaks inside the prompt boxes exist only to fit the page: paste the whole box as one message.

### Step 1 - /speckit.constitution: project rules

**Purpose:** fix the non-negotiable rules (non-root, truthful data, honest carrier-aggregation wording) so every later step obeys them.

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.constitution Create the constitution for "FbRadioProbe", a Java Android app that, on a
normal (non-rooted, stock) phone, records location, cellular radio, device and network-traffic
measurements while the user uses the official Facebook app (com.facebook.katana, and
com.facebook.lite if installed).
Principles (each must be testable; use MUST / MUST NOT):
1. Non-root only. The app MUST run on unmodified Android 12+ (API 31+) phones. It MUST NOT
require root, ADB-granted privileged permissions, platform signature, carrier privileges,
Xposed/Frida/hooking, or a modified Facebook APK. Permissions of the READ_PRECISE_PHONE_STATE
/ READ_PRIVILEGED_PHONE_STATE class MUST NOT be used.
2. Truthful data. A value that cannot be measured MUST be stored as NULL with a reason code
(NOT_COLLECTABLE_NON_ROOT, PERMISSION_DENIED, PERMISSION_LIMITED, DEVICE_DID_NOT_REPORT,
NOT_APPLICABLE_RAT, NO_SERVICE). Values MUST NOT be fabricated, defaulted to 0, or guessed.
Android sentinel values (Integer.MAX_VALUE, CellInfo.UNAVAILABLE, -1 channel numbers) MUST
become NULL.
3. Measured vs derived vs estimated. Every field has exactly one availability class (DIRECT,
GENERATED, DEVICE_DEPENDENT, DERIVED_OR_ESTIMATED, NOT_COLLECTABLE) in one data dictionary.
Derived or estimated values MUST carry a source and a confidence.
4. Carrier aggregation honesty. The app MUST NOT claim carrier aggregation is "active". On a
non-rooted phone only "reported as multiple serving cells" is observable. Code, UI, CSV and
docs MUST say "reported".
5. Public APIs only. Only documented public Android SDK APIs. No hidden/non-SDK APIs, no
reflection into framework internals, no parsing of ServiceState.toString().
6. Privacy and consent. Explicit in-app consent and a rationale screen per permission. Collect
only the dictionary fields. MUST NOT read Facebook content (posts, messages, names, other
users' data). MUST NOT store packet payloads (only counters and host names). Data stays on the
device unless the user exports it. No advertising or analytics SDKs.
7. Low overhead. Collection MUST NOT visibly degrade Facebook playback. Sampling interval is
configurable (default 1 s). Battery impact is measured and reported.
8. Engineering. Java (language level 17), AndroidX, Gradle. No Kotlin in app source. JUnit tests
for all parsing and conversion code. Instrumented tests on a physical phone for radio APIs.
9. Verification before claims. A field is "done" only when a validation note records how it was
cross-checked on a real phone. Unverified behaviour is documented as unverified.
Governance: any change to the data dictionary MUST be reflected in the spec, plan and tasks
before code changes.
```

**Creates/updates:** `.specify/memory/constitution.md`.
**Review checkpoint:** principles 1, 2, 4 and 5 are present with MUST/MUST NOT wording; no principle weakens the non-root rule.

### Step 2 - /speckit.specify: what to build and why

**Purpose:** capture requirements and the 44-field data dictionary. The prompt deliberately avoids Android API names (those belong to the plan).

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.specify Build "FbRadioProbe": an Android app for field measurements on a normal,
non-rooted phone. While a tester uses the official Facebook app (especially Reels),
FbRadioProbe records time-stamped rows that combine location, cellular radio quality, an
estimate of the video data rate, and device context. It never modifies, hooks or automates
Facebook.
WHY: Researchers need to relate Facebook video experience to radio conditions without rooting
phones or modifying Facebook. They also need an honest record of which values could NOT be
measured and why.
USERS: Field tester (starts/stops sessions, uses Facebook). Analyst (opens the exported CSV).
USER STORIES (priority order):
P1 - Start/stop a session. The tester grants the needed permissions through guided screens, taps
Start, uses Facebook normally, taps Stop. A unique session_id exists; rows record
app_foreground so Facebook-foreground rows can be filtered.
P1 - Record rows at a configurable interval (default 1 s) containing every field of the data
dictionary below, using NULL plus a reason code whenever a value is unavailable.
P2 - Estimate the video data rate while Facebook is in the foreground, with a source tier and a
confidence on every estimate.
P2 - Approximate watch time and identify the CDN host name where technically possible.
P3 - Export a session as CSV plus a data-availability report to a location the tester chooses.
P3 - Live screen showing current values and an availability indicator per field.
DATA DICTIONARY (normative; 44 fields). Column names are snake_case versions of the requester's
names; original names are in [brackets].
DIRECT (collected when permissions are granted): timestamp [timestamp, Current Timestamp];
segment_start_timestamp [Timestamp]; lat; lon; operator; network_type [Connection Type];
signal_level [Signal Level]; app_foreground; device_model; os_version; battery_pct.
GENERATED BY THE APP: session_id; sync_state; ca_source; bitrate_source
(tier1/tier2/tier3/none); bitrate_confidence (high/low).
DEVICE-DEPENDENT (collected when the phone reports them, otherwise NULL +
DEVICE_DID_NOT_REPORT): rsrp; rsrq; sinr; cqi; rssi; timing_advance; cell_id; pci; band;
frequency; cell_bandwidths [ca_detail, Cell Bandwidths]; nr_rsrp; nr_rsrq; nr_sinr; nr_pci;
nr_frequency.
DERIVED OR ESTIMATED (always labelled as such): est_cell_distance [Est. Cell Distance]; ca_flag
[Carrier Aggregation] meaning "reported as multiple serving cells", never "active";
watch_duration_s [Watch Duration (s)] approximate; cdn_host [CDN URL] host name only, the full
CDN URL cannot be collected; estimated_bitrate_kbps [may be empty], a network data-rate
estimate and not the player's bitrate.
NOT COLLECTABLE ON A NON-ROOTED PHONE (columns exist, always NULL with reason
NOT_COLLECTABLE_NON_ROOT; UI and export say so): reel_number [Reel #]; reel_duration [Reel
Duration]; current_quality_label [Current Quality Label]; buffer_health_s [Buffer Health (s)];
max_resolution [Max Resolution]; reel_url [Reel URL]; playing_bitrate_kbps [Playing Bitrate
(kbps)].
SUPPORTING FIELDS: transport (CELLULAR/WIFI/NONE); null_reasons (per-field reason codes);
watch_duration_basis; schema_version.
FUNCTIONAL RULES:
- All 44 dictionary fields appear in the live screen, the stored rows and the CSV, in dictionary
order. No column is ever omitted.
- Sentinel or unknown values become NULL, never 0.
- ca_flag is TRUE only when the phone reports two or more serving cells, FALSE when it reports
exactly one, NULL when it reports none. UI, CSV notes and docs say "reported", never "active".
- When Facebook is not in the foreground, no video-rate estimate is produced (bitrate_source =
none).
- With only approximate location permission, lat/lon are recorded but cell identity fields may
be NULL with reason PERMISSION_LIMITED.
EDGE CASES: no SIM or airplane mode; Wi-Fi connected; dual SIM; permission revoked mid-session;
Facebook Lite instead of Facebook; phone reboot; another VPN already active; battery saver.
SUCCESS CRITERIA: (1) On two different non-rooted phones a 10-minute Facebook session yields at
least 95 percent of the expected rows. (2) No row holds a fabricated value; every NULL has a
reason. (3) The data-availability report lists, per field, the share of non-NULL rows. (4)
Facebook video keeps playing normally with the app running. (5) The app installs and runs with
no root, no ADB-granted privileged permission and no modified Facebook.
OUT OF SCOPE: rooted phones; modifying or hooking Facebook; reading Facebook content or other
users' data; reading packet payloads; iOS; any server back end (export only in v1).
```

**Creates:** a numbered feature folder under `specs/` (for example `specs/001-.../spec.md`), a quality checklist, and usually a feature Git branch.
**Review checkpoint:** count the dictionary: 11 + 5 + 16 + 5 + 7 = 44 fields; the seven NOT COLLECTABLE fields are listed as such; ca_flag says "reported"; any `[NEEDS CLARIFICATION]` markers will be handled in Step 3.

### Step 3 - /speckit.clarify: resolve the open definitions

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.clarify Ask one question at a time and give your recommended default for each. Focus
only on: (1) the exact meaning of segment_start_timestamp versus timestamp; (2) the meaning
and allowed values of sync_state; (3) the definition of the bitrate_source tiers
tier1/tier2/tier3/none and the rules for bitrate_confidence; (4) the sampling model (periodic
versus event-driven rows) and the default interval; (5) which cell feeds rsrp, rsrq, sinr,
cell_id, pci and band when both LTE and NR are reported; (6) session start and end rules; (7)
behaviour while connected to Wi-Fi. Record every answer in the Clarifications section of
spec.md and do not add new features.
```

The agent asks questions one by one. Answers to give (change them if your research needs differ):

| Question | Recommended answer |
|---|---|
| timestamp vs segment_start_timestamp | timestamp = UTC epoch ms when the row was sampled; segment_start_timestamp = UTC epoch ms when the current watch segment started (reset when Facebook returns to the foreground or the Reels screen changes, if detectable). |
| sync_state | PENDING (default), EXPORTED after CSV export; UPLOADED and FAILED reserved for a future server. |
| bitrate tiers / confidence | tier1 reserved and never emitted; tier2 = VPN per-flow estimate; tier3 = device-wide counters; none = no estimate. confidence high only for tier2 with steady window, Facebook foreground and video host matched; otherwise low. |
| Sampling model | Periodic 1 s rows plus an extra row on cell change, network type change or Facebook foreground/background change. |
| LTE vs NR cell | Generic rsrp/rsrq/sinr/cell_id/pci/band describe the registered primary cell (LTE anchor in NSA); nr_* fields describe the NR cell when the phone reports it. |
| Session boundaries | Starts on Start; auto-ends if Facebook has been in the background for 30 minutes or the user taps Stop. |
| Wi-Fi | Keep writing rows; set transport = WIFI; cellular fields are recorded if the phone still reports them; video estimates are tier3 at most and confidence low. |

**Review checkpoint:** spec.md has a Clarifications section containing exactly these decisions and no unresolved markers.

### Step 4 - /speckit.plan: technical design in Java

**Purpose:** choose the Java/Android design and force the risky unknowns to become spikes instead of assumptions.

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.plan Technology and architecture decisions (all must stay within the constitution):
STACK: Java (language level 17), single Gradle module "app", AndroidX, ViewBinding, Material
components. minSdk 31, compileSdk and targetSdk = latest stable. No Kotlin in app code.
Package: com.example.fbradioprobe.
STORAGE: Room (annotationProcessor) over SQLite. One MeasurementRow entity with the 44
dictionary columns plus transport, null_reasons (JSON), watch_duration_basis, schema_version.
CSV export through the Storage Access Framework (ACTION_CREATE_DOCUMENT).
RUNTIME: one foreground Service (foregroundServiceType=location) started from the visible
Activity. A single-threaded ScheduledExecutorService samples every 1 s and writes batches to
Room.
SOURCES (public SDK APIs only; for every API, verify permission and API level on
developer.android.com for the target API level instead of guessing):
- Time: System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos().
- Location: FusedLocationProviderClient (Play services) with LocationManager fallback.
- Telephony: TelephonyManager (per-subscription instance), TelephonyCallback
(ServiceStateListener, DisplayInfoListener, SignalStrengthsListener, CellInfoListener) plus
requestCellInfoUpdate(). LTE: CellSignalStrengthLte, CellIdentityLte. NR:
CellSignalStrengthNr, CellIdentityNr. Bandwidths: ServiceState.getCellBandwidths(). NEVER use
PhysicalChannelConfigListener (needs READ_PRECISE_PHONE_STATE), hidden APIs, reflection, or
ServiceState.toString() parsing.
- Frequency and band: convert EARFCN (3GPP TS 36.101) and NRARFCN (3GPP TS 38.104) in a
pure-Java, unit-tested class; always keep the raw channel numbers.
- Foreground detection: UsageStatsManager.queryEvents for com.facebook.katana and
com.facebook.lite (declare them in <queries>).
- Battery and device: BatteryManager, android.os.Build.
- Video-rate estimate: tier2 = local VpnService limited with addAllowedApplication() to the
Facebook package(s); count downlink bytes per flow and read the TLS SNI / DNS name for
cdn_host. tier3 = device-level TrafficStats/NetworkStatsManager deltas while Facebook is
foreground. Otherwise none. Store counters and host names only, never payloads. Document that
TrafficStats returns UNSUPPORTED for other apps' UIDs.
- Watch time: OPTIONAL AccessibilityService, restricted to the Facebook package, only to detect
that a Reels screen is visible, storing no on-screen content. If spike S5 fails,
watch_duration_basis = FACEBOOK_FOREGROUND.
- Carrier aggregation: implement exactly the spec rules. ca_source in {SERVICE_STATE_BANDWIDTHS,
DISPLAY_INFO_INDICATOR, NONE}. A display indicator never sets ca_flag to TRUE by itself.
RESEARCH SPIKES (run first on a physical non-rooted phone with a SIM; record evidence in
research.md; never invent results):
S1 per-field availability of every DEVICE-DEPENDENT field on at least two phones from different
manufacturers.
S2 carrier aggregation: log getCellBandwidths() every second under known CA conditions, compare
with "adb shell dumpsys telephony.registry", measure lag and stickiness, and state what can
and cannot be concluded.
S3 does a location-type foreground service keep location and cell info flowing while Facebook is
in the foreground, or is ACCESS_BACKGROUND_LOCATION needed.
S4 VPN forwarding feasibility (TCP, UDP, DNS, QUIC), SNI visibility, overhead, effect on
Facebook video, and NetworkStatsManager granularity; decide build versus reuse and check
licenses.
S5 whether Facebook Reels screens are detectable through accessibility.
S6 latency of foreground detection with UsageStatsManager.
S7 achievable sampling interval of cell-info updates.
DELIVERABLES: plan.md, research.md (spike plans with empty result sections), data-model.md (Room
entity, enums, null-reason codes), contracts/ (csv-schema.md and the data dictionary),
quickstart.md (build, install, grant special access, run a session, pull the CSV).
```

**Creates:** `plan.md`, `research.md`, `data-model.md`, `contracts/`, `quickstart.md`.
**Review checkpoint:** plan.md lists no hidden API and no privileged permission; research.md contains S1 to S7; data-model.md has the 44 columns. If the agent proposes root, Xposed, a Facebook hook or READ_PRECISE_PHONE_STATE, reject and re-run the step.

### Step 5 - /speckit.checklist: test the written requirements

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.checklist Create a requirements-quality checklist (unit tests for the written
requirements, not for code) covering: (1) all 44 dictionary fields have a class, a source, a
null-reason rule and a place in the CSV; (2) every NOT_COLLECTABLE field is explicitly marked
and never described as collected; (3) the word "active" never describes carrier aggregation;
(4) every permission and special access is justified and the list contains nothing privileged;
(5) privacy: no Facebook content, no payload storage, consent flow defined; (6) every
estimate has a source and a confidence; (7) all open definitions from clarification are
resolved.
```

**Review checkpoint:** every unchecked item is either fixed in spec.md/plan.md (re-run the relevant step) or consciously accepted in writing.

### Step 6 - /speckit.tasks: build the task list

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.tasks Generate tasks grouped by user story. Put research spikes S1 to S7 first as
blocking tasks, each with the exact evidence file it must produce under the feature folder.
Add one implementation task plus one JUnit test task per field group (time/location, telephony
LTE, telephony NR, bandwidths and CA rules, EARFCN/NRARFCN conversion, foreground detection,
battery/device, video-rate estimate, CSV export, availability report). Add instrumented-test
tasks wherever a physical phone is required. Mark independent tasks [P]. End with a "field
validation on device" phase containing one task per NOT_COLLECTABLE field proving it is stored
as NULL with reason NOT_COLLECTABLE_NON_ROOT and shown as such in the UI and CSV, and one
task proving the CA wording rules.
```

**Creates:** `tasks.md`.
**Review checkpoint:** spikes come first; no task says it will collect a NOT COLLECTABLE field; every field group has an implementation and a test task.

### Step 7 - /speckit.analyze: cross-check before coding

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.analyze Report only; do not modify files. Check specifically: (1) any requirement, plan
item or task that claims to collect a NOT_COLLECTABLE field; (2) any use of the word "active"
for carrier aggregation; (3) any hidden API, reflection, or privileged permission; (4) every
one of the 44 fields traces from spec to plan to at least one task and one test; (5) conflicts
between the constitution and the plan; (6) tasks that depend on a spike result but are
scheduled before that spike. List findings by severity with file and line references.
```

**Review checkpoint:** no CRITICAL findings. Fix findings by editing the spec/plan/tasks through their commands, then re-run analyze.

### Step 8 - /speckit.implement: build in controlled phases

Do not run one giant implement. Use these five prompts in order. The phone-dependent spikes need you in the loop: the agent cannot see your phone's radio, so you paste real logs back.

#### 8a. Foundations

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.implement Execute ONLY the Setup and Foundational phases from tasks.md: Gradle
configuration, package structure, Room entity and DAO, null-reason enums, data-dictionary
constants, EARFCN/NRARFCN conversion classes with JUnit tests. Mark tasks complete as you go.
Run ./gradlew testDebugUnitTest and show me the result. Stop after these phases and wait for
my review.
```

#### 8b. Spikes S1, S2, S3, S6, S7 (tooling first, evidence from you)

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.implement Execute the research-spike tasks S1, S2, S3, S6 and S7 only. For each spike
build the smallest debug screen or logger needed, then tell me exactly what to do on the phone
and which log to paste back. Do NOT write result text into research.md until I paste real
logs; never invent evidence. Stop after producing the spike tooling.
```

#### 8c. Update research, then spikes S4 and S5

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.implement Using the evidence I pasted, update research.md and adjust plan.md only where
the evidence contradicts it. Then execute spikes S4 (VPN feasibility) and S5 (accessibility)
the same way: build the minimal tooling, instruct me, wait for my real logs. Do not start User
Story 1 until I say so.
```

#### 8d. Core stories

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.implement Execute User Story 1 and User Story 2 tasks from tasks.md using the spike
evidence. Rules: every NULL needs a reason code; CA fields follow the spec rules exactly; the
word "active" must not appear for carrier aggregation; no hidden APIs. After each phase run
./gradlew testDebugUnitTest and ./gradlew assembleDebug and report failures honestly.
```

#### 8e. Export, live screen and validation

**PROMPT TO PASTE INTO YOUR AI AGENT, EXACTLY AS WRITTEN**

```text
/speckit.implement Execute the remaining user stories (export, availability report, live screen)
and the final "field validation on device" phase. For any task that needs the phone, give me
the exact steps and wait for my pasted output. At the end, produce a validation note per field
in specs/<feature>/validation.md that says VERIFIED, PARTIAL or UNVERIFIED with the evidence
used.
```

---

## 8. Build, run and validate commands

**COMMAND (run in a terminal)**

```bash
# From the project root (Windows: use gradlew.bat)
./gradlew clean testDebugUnitTest
./gradlew assembleDebug
./gradlew installDebug # phone connected, USB debugging on
./gradlew connectedDebugAndroidTest # instrumented tests on the phone
adb devices # the phone must be listed as "device"
adb logcat -s FbRadioProbe # use the log tag your code defines
```

### Developer-only shortcuts (debug builds, your own test phone; the shipped app never relies on adb)

**COMMAND (run in a terminal)**

```bash
# Grant runtime permissions without tapping dialogs
adb shell pm grant com.example.fbradioprobe android.permission.ACCESS_FINE_LOCATION
adb shell pm grant com.example.fbradioprobe android.permission.READ_PHONE_STATE
adb shell pm grant com.example.fbradioprobe android.permission.POST_NOTIFICATIONS
# Grant Usage access
adb shell appops set com.example.fbradioprobe GET_USAGE_STATS allow
# Cross-check telephony state against what the app logged (carrier aggregation, signal, cells)
adb shell dumpsys telephony.registry
# Inspect the database of a debuggable build
adb shell run-as com.example.fbradioprobe ls databases
# Pull an exported CSV
adb pull /sdcard/Download/fbradioprobe_session.csv .
```

**Notes:** the exact output of `dumpsys telephony.registry` differs between Android versions and manufacturers; treat it as a cross-check, not ground truth. `POST_NOTIFICATIONS` exists from Android 13.

### Validation protocol per class

| Class | How to prove it works |
|---|---|
| DIRECT | Compare with the phone's own information (battery %, model, Android version in Settings, operator name). For lat/lon compare with a maps app outdoors. |
| DEVICE-DEPENDENT | Run S1 on at least two phones. Report per-field non-NULL share. A field that is always NULL on a phone is a finding, not a bug, if the API returned UNAVAILABLE. |
| Radio values | Compare rsrp/rsrq/sinr/cell_id/pci/EARFCN with a reputable third-party cell-info app and with dumpsys on the PC at the same moment; allow a few dB of difference. |
| Carrier aggregation | Three 5-minute runs in places known to have CA and three where it is not used; compare ca_flag/ca_detail with dumpsys and note any stickiness. Conclusion must stay "reported". |
| DERIVED / ESTIMATED | Throughput estimate: compare tier2 numbers against a known file download in Facebook's traffic; document the error. Distance: compare with the known tower position if available. |
| NOT COLLECTABLE | Export a session and confirm all seven columns are NULL with reason NOT_COLLECTABLE_NON_ROOT, and the UI says so. |
| Overhead | Play the same reels with and without the app; note stalls and battery drain per 10 minutes. |

---

## 9. Permissions and user-granted access checklist

| Item | Why | How the user grants it |
|---|---|---|
| ACCESS_FINE_LOCATION (+ COARSE) | lat/lon and cell identity | Runtime dialog; choose Precise, not Approximate. |
| READ_PHONE_STATE | network type, display info, service state | Runtime dialog. |
| FOREGROUND_SERVICE + FOREGROUND_SERVICE_LOCATION; service type location | Keep sampling while Facebook is in front | Manifest declaration (API 34+ needs the location type permission). |
| POST_NOTIFICATIONS (API 33+) | Show the foreground-service notification | Runtime dialog. |
| ACCESS_BACKGROUND_LOCATION | Only if spike S3 proves it is needed | Separate settings step; avoid if possible. |
| PACKAGE_USAGE_STATS (Usage access) | app_foreground, watch time | Settings > Special app access > Usage access (the app opens this screen). |
| VPN consent (`VpnService.prepare`) | tier2 bitrate estimate and cdn_host | System VPN dialog on first start. |
| Accessibility service (optional) | Detect that a Reels screen is visible | Settings > Accessibility; on Android 13+ a side-loaded app may first need "Allow restricted settings" in its App info. |
| `<queries>` for com.facebook.katana and com.facebook.lite | Package visibility on Android 11+ | Manifest declaration. |

**Must NOT appear in the manifest:** `READ_PRECISE_PHONE_STATE`, `READ_PRIVILEGED_PHONE_STATE`, `MODIFY_PHONE_STATE`, any signature-level permission. If a prompt or plan asks for them, it contradicts the non-root requirement.

---

## 10. Troubleshooting

| Symptom | Likely cause and fix |
|---|---|
| `specify: command not found` | uv's tool folder is not on PATH. Run `uv tool update-shell`, reopen the terminal. |
| Unknown option `--integration` (or `--ai`) | Your Specify version uses the other flag. Run `specify init --help`. |
| `/speckit.*` commands do not appear | Init failed or ran for another agent. Re-run `specify init --here --force --integration <agent>` in the repo root; restart the agent. Try the hyphen spelling `/speckit-specify`. |
| Init refuses a non-empty folder | Use `--here` with `--force` as shown in Section 6.2. |
| All radio fields are NULL | Location or Phone permission missing or only Approximate granted; Location switch off; no SIM/airplane mode. Check null_reasons. |
| Fields NULL only on one phone | Expected for DEVICE-DEPENDENT fields (CQI, SINR, TA, RSSI are frequently UNAVAILABLE). Record it in S1. |
| Cell info stale while Facebook is in front | Foreground service not started from the visible app, wrong service type, or OEM battery restrictions. Re-test with spike S3; exempt the app from battery optimization. |
| app_foreground is always false | Usage access not granted, or the `<queries>` entry for the Facebook package is missing. |
| Facebook loses connection when VPN starts | The forwarder drops packets (UDP/QUIC/DNS). Fix in spike S4 or disable tier2 and fall back to tier3. |
| Cannot enable the accessibility service | Android 13+ restricted settings for side-loaded apps; open App info > menu > Allow restricted settings. |

---

## 11. What I verified, and what you must still verify

### Checked against sources while preparing this guide

- **Spec Kit:** install via `uv tool install specify-cli --from git+https://github.com/github/spec-kit.git@vX.Y.Z`; `specify init` with `--integration` and `--here --force`; commands constitution, specify, clarify, plan, tasks, analyze, implement, checklist; the dot/hyphen/`$` command spellings (github.github.com/spec-kit/installation.html and the project README).
- `ServiceState.getCellBandwidths()` is public since API 28 and describes the current serving cells (developer.android.com/reference/android/telephony/ServiceState).
- `ServiceState.isUsingCarrierAggregation()` is hidden and equals "more than one bandwidth" or the registration flag documented as "configured" (AOSP `ServiceState.java`, `NetworkRegistrationInfo.java`); the `RatRatcheter` logic can retain the larger bandwidth set (AOSP `RatRatcheter.java`).
- `PhysicalChannelConfigListener` requires `READ_PRECISE_PHONE_STATE` or carrier privileges (developer.android.com/reference/android/telephony/TelephonyCallback.PhysicalChannelConfigListener).
- `TrafficStats.getUidRxBytes()` returns UNSUPPORTED for other apps' UIDs since Android N (developer.android.com/reference/android/net/TrafficStats).

### Stated from my knowledge and NOT re-verified here: confirm in the spikes

- Exact API levels and permission requirements of individual `CellSignalStrength*` / `CellIdentity*` methods and `TelephonyCallback` listeners, and the READ_PHONE_STATE vs newer basic-phone-state permissions per Android version.
- Foreground-service type rules per Android version and whether cell info keeps flowing in the background under a location-type service.
- Facebook package names, the host-name patterns of its CDN, whether Facebook's traffic uses QUIC on your network, and what its Reels screen exposes to accessibility.
- Output format of `adb shell dumpsys telephony.registry`, the minimum Python version of your Spec Kit release, and the exact file names Spec Kit generates.
- Behaviour differs between manufacturers and Android versions. **Nothing in this guide was executed on a real phone or with a real Spec Kit run in this session.**
