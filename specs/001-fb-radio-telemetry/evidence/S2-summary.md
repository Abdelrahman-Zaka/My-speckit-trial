# S2 summary: carrier aggregation reporting

**Task**: T024 / T028 | **Phone**: Samsung Galaxy A72 (SM-A725F), Android 14, LTE only, Wi-Fi off |
**Date**: 2026-12-08

## Runs

| Run | Files | Use |
|---|---|---|
| Valid run | `S2-SM-A725F-20261208-100959.log` (app, 703 BW lines, 10:09:59 to 10:22:04, `END reason=user_stop`) + `S2-dumpsys-20261208-102159.txt` (PC reference, 634 samples about every 1.14 s, 10:09:55 to 10:21:59) | all results below |
| First attempt | `S2-SM-A725F-20261208-093412.log` (app only) | not the S2 run: airplane mode came at about 19 min instead of 10, and the PC capture did not run (tool bug, fixed). Kept as one extra observation (note 4). |

Timeline of the valid run (tester): idle 0 to 3 min, Reels 3 to 6, idle 6 to 8, Reels 8 to 10,
then airplane mode. From the logs: airplane on at 10:20:21, off at 10:20:51 (30 s), mobile data
back at 10:20:52.

The reference capture reads the same `ServiceState` cell bandwidths through `dumpsys
telephony.registry`, plus the physical channel configs (number of serving carriers), which the
app itself must never use (`READ_PRECISE_PHONE_STATE`, constitution I). It is evidence only.

## Results

**1. The app reads exactly what the system holds.** In 669 of 672 app samples on mobile data, the
app's `getCellBandwidths()` array equals the dumpsys array of the nearest earlier sample; the 3
others are changes that fell between two samples. Every change appears in both within about 1 s.

**2. The bandwidth array often does not match the real number of serving carriers.** App samples
on mobile data, compared with the number of serving physical channels in dumpsys:

| App `getCellBandwidths()` | 1 serving carrier | 2 | 3 |
|---|---|---|---|
| empty `[]` (409 samples) | 128 | 7 | **274** |
| 1 entry (3 samples) | 3 | 0 | 0 |
| 3 entries (260 samples) | **25** | 2 | 233 |

- **Empty does not mean "no CA".** 281 of 409 empty samples (69 %) had 2 or 3 serving carriers.
  The longest stretch: empty from 10:13:32 to 10:20:52 (about 7 min, including both Reels
  periods) while dumpsys showed 3 serving carriers most of the time.
- **3 entries can be stale.** 27 of 260 samples with 3 entries (10 %) had fewer serving carriers
  at that moment (25 with only 1). So a TRUE from the array is "reported", not proof of CA at
  that second.
- One entry was seen only 3 times (10:12:13 to 10:12:16), with 1 serving carrier: correct.

**3. The display override is not a CA indicator either.** In dumpsys, the override was LTE_CA with
only 1 serving carrier in 118 samples, and NONE with 3 serving carriers in 4. It flaps often:
there were 45 display callbacks in 12 min, some lasting under 1 s.

**4. Stickiness (first attempt).** In the first attempt the array was empty for about 18 min,
while the display showed LTE_CA. Three 20 MHz entries appeared only after the phone
re-registered on the network after airplane mode.

## What can and cannot be concluded

- `getCellBandwidths()` length ≥ 2 → "phone reported multiple serving cells" (`ca_flag` TRUE,
  `ca_source` SERVICE_STATE_BANDWIDTHS) is a fair statement of what was reported, but it can be up
  to some seconds stale. It must never be called measured CA.
- An empty array must be NULL (unknown), never FALSE. This matches spec FR-011/FR-012.
- Display LTE_CA must stay "indicator only" and never set TRUE. This matches the plan's rule.
- Length 1 → FALSE was correct in the only 3 samples seen. The sample is small.

The plan's CA rules (plan.md, Rules) are confirmed and need no change. The stale cases in the
table are the "stickiness note" for `CaClassifier` (T055) and for the CSV notes and report.
