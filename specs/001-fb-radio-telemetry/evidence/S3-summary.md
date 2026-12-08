# S3 summary: location and cell info while Facebook is in front

**Task**: T025 / T028 | **Phone**: Samsung Galaxy A72 (SM-A725F), Android 14 | **Date**: 2026-12-08

## Run

`S3-SM-A725F-20261208-143255.log`: 14:32:55 to 14:45:08, `END reason=user_stop`, 720 status lines
(one per second), no `ERR` lines, no gaps. Permissions: fine and coarse location, phone,
notifications, Usage access; **`ACCESS_BACKGROUND_LOCATION` not granted** (`bg_location=0`), and it
is not declared in the debug manifest.

Location: fused provider, `PRIORITY_HIGH_ACCURACY`, 1 s interval, requested by the location-type
foreground service that was started from the visible activity. Cell info: a passive
`CellInfoListener` plus a `requestCellInfoUpdate()` every second.

Phases (from the Facebook foreground events in the log, and the tester's runbook):

| Phase | Time | Length |
|---|---|---|
| Facebook in front (feed and Reels) | 14:33:03 to 14:43:05 | 10 min |
| Home screen, Facebook in background, screen on | 14:43:05 to about 14:44:05 | about 1 min |
| Screen locked | about 14:44:05 to about 14:45:05 | about 1 min |

## Results

| Phase | Location fixes | Fix age (status lines) | Passive cell-info callbacks | Fresh request |
|---|---|---|---|---|
| Facebook in front (592 s) | 280 (about 1 every 2.1 s), accuracy avg 21 m | avg 2.8 s, max 10.6 s | 298 (about 1 every 2 s), age max 2.1 s | 592 of 592 answered, about 27 ms, registered-cell age max 1.9 s |
| Background, screen on | about 1 per second | under 1.1 s | about every 2 s | answered |
| Screen locked | slowed to 1 every few seconds | up to 8.7 s | about every 6 s | answered, registered-cell age up to 9.2 s |

- The service ran as a foreground service the whole time (process importance 125).
- Mobile data (`transport=CELL`) throughout.
- Facebook entering and leaving was detected (one RESUMED at 14:33:03, PAUSED/STOPPED at 14:43:05).
  The first 15 event lines at 14:32:56 are older events from the minute before the run (the
  usage-events query looks back in time); they are not part of the result.

## Answer

A location-type foreground service started from the visible activity **keeps location and cell
info flowing while Facebook is in front**, in the background and even with the screen locked,
**without `ACCESS_BACKGROUND_LOCATION`**. Decision D7 stands: the permission stays out of the app.

Points for the implementation:

- Fixes arrive about every 2 s with Facebook in front, not every 1 s, so a 1 s row often reuses a
  fix that is 1 to 3 s old (worst seen 10.6 s). lat/lon in a row are therefore the latest fix,
  not a position measured at the row's timestamp.
- With the screen locked, both location and cell info get older (up to about 9 s).
- Indoors or outdoors was not recorded for this run; the 21 m average accuracy is given without
  that context.
