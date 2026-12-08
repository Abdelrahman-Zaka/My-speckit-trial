# S6 summary: Facebook foreground detection delay

**Task**: T026 / T028 | **Phone**: Samsung Galaxy A72 (SM-A725F), Android 14, Facebook
`com.facebook.katana` 589.0.0.103.55 | **Date**: 2026-12-08

## Method

The probe polls `UsageStatsManager.queryEvents()` every 500 ms and logs a STATE line when its
"Facebook in front" state changes. Reference: the system event log (`logcat -b events`) on the same
phone clock, filtered to Facebook lines only. Facebook entered the front at
`wm_on_top_resumed_gained_called` (run 2) or `wm_set_resumed_activity` (run 1), and left it at
`wm_on_top_resumed_lost_called`. Delay = app STATE time − reference time.

## Runs

| Run | Files | Switches | Use |
|---|---|---|---|
| 2 (valid) | `S6-SM-A725F-20261208-181427.log` + `S6-events-20261208-182259.txt` | 21 visits of 6.7 to 15.8 s, plus 3 blips under 1 s | main result |
| 1 | `S6-SM-A725F-20261208-175816.log` (its reference file was overwritten by run 2; numbers measured before that) | 10 visits of 8 to 16 s | supporting result |

Both runs ended with `END reason=user_stop`, no `ERR` lines.

## Results

Run 2, the 20 visits after 18:14:45 (the first visit is affected by the bug below):

| Transition | Median | 90 % within | Worst |
|---|---|---|---|
| Facebook came to the front | 0.29 s | 0.48 s | 0.52 s |
| Facebook left the front | 0.31 s | 0.53 s | 0.56 s |

- Every entry and exit was detected, with no false transitions after the first visit.
- Usage events themselves become visible about 0.27 s after their own timestamp (median of 69
  Facebook events, worst 0.50 s); the rest is the 500 ms polling.

Run 1: entry median 0.52 s (worst 1.66 s, the first switch, a cold start of Facebook whose usage
event became visible 1.6 s late); exit median 0.24 s (worst 0.54 s). All 10 entries and exits
detected.

## Bug found (fixed in the spike tool; applies to US1)

At 18:14:31 Facebook moved between two of its own screens (`ImmersivePortraitActivity` to
`ImmersiveActivity`, the Reels viewer). The usage events came in this order: old screen PAUSED, new
screen RESUMED, **old screen STOPPED**. The tracker treated any Facebook PAUSED/STOPPED as "left",
so it reported Facebook **not** in front for 9.3 s (18:14:32.5 to 18:14:41.9) while it was.

Fix: Facebook is in front while the Facebook activity that resumed last has not paused or
stopped; PAUSED/STOPPED of an older Facebook activity is ignored; any other app's RESUMED means
Facebook left (`FbForegroundTracker.State`, JUnit `FbForegroundStateTest`). The production
`ForegroundDetector` must use the same rule.

Facebook activities seen: `LoginActivity` (run 1), `immersiveactivity.ImmersiveActivity` and
`immersiveactivity.ImmersivePortraitActivity` (run 2). The detector must not depend on a list of
class names, only on the package.

## Answer

With 500 ms polling, Facebook foreground changes are detected within about 0.3 s typically and
0.6 s at worst (1.7 s on a cold start). That is fine for 1 s rows: `app_foreground` can be wrong for
at most the first row after a switch.
