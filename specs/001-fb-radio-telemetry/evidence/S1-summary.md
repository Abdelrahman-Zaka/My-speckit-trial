# S1 summary: which radio fields the phone reports

**Task**: T023 / T028 | **Phone**: Samsung Galaxy A72 (SM-A725F), Android 14, build
UP1A.231005.007.A725FXXSBFYC1, SIM 1 on LTE (SIM 2 out of service) | **Date**: 2026-12-08

## Runs

| Run | Log file | Place | Network icon | Time | Ticks (1 s) |
|---|---|---|---|---|---|
| A | `S1-SM-A725F-20261208-102222.log` | outdoors, walking | 4G+ | 10:22:22 to about 10:35 (cut by a debug reinstall, no `END` line; every line before is complete) | 758 |
| B | `S1-SM-A725F-20261208-092234.log` | indoors, deep inside the building | 4G+ | 09:22:34 to 09:32:27, `END reason=user_stop` | 573 |

No `ERR` lines, no gaps over 3 s, clock never goes backwards. Each tick takes about 1.03 s (1 s wait
after a capture of about 30 ms).

## Share of ticks with a value (serving cell from `requestCellInfoUpdate()`)

A value of `2147483647` (UNAVAILABLE) or an empty array counts as not reported.

| Dictionary field | Source | A outdoors | B indoors | Range seen |
|---|---|---|---|---|
| rsrp | `CellSignalStrengthLte.getRsrp()` | 100 % | 73 % | A −103..−65, B −96..−90 dBm |
| rsrq | `getRsrq()` | 100 % | 73 % | A −20..−8, B −14..−11 dB |
| sinr | `getRssnr()` | 100 % | 73 % | A −7..8, B 3..12 dB |
| cqi | `getCqi()` | **0 %** | **0 %** | never reported |
| rssi | `getRssi()` | 100 % | 73 % | A −67..−51, B −63..−55 dBm (see note 3) |
| timing_advance | `getTimingAdvance()` | 99 % | 73 % | A 0..5, B 0..1 |
| cell_id | `CellIdentityLte.getCi()` | 100 % | 73 % | 12 cells in A, 1 in B |
| pci | `getPci()` | 100 % | 73 % | A 12..491, B 438 |
| band | `getBands()` | 100 % | 73 % | A [1] and [3], B [3] |
| frequency | `getEarfcn()` (converted to MHz by `ChannelConverter`) | 100 % | 73 % | EARFCN 500 (band 1) and 1850 (band 3) |
| (no field) | `CellIdentityLte.getBandwidth()` | 0 % | 0 % | never reported |
| cell_bandwidths | `ServiceState.getCellBandwidths()` | 28 % non-empty | **0 %** non-empty | `[20000,20000,20000]` 170, `[20000,20000]` 34, `[20000,20000,10000]` 6, `[20000]` 2 ticks (A) |
| nr_rsrp, nr_rsrq, nr_sinr, nr_pci, nr_frequency | `CellSignalStrengthNr` / `CellIdentityNr` | no NR cell | no NR cell | the A72 is 4G only, so not testable here |

Every tick had exactly one registered (serving) cell when the list was not empty. The serving
cell's `conn` was always 0 (`getCellConnectionStatus()` = NONE) even while data was flowing.

## Notes

1. **Run B, first 154 ticks empty.** From 09:22:34 to 09:25:11 every `requestCellInfoUpdate()`
   answer was an empty list (n=0). After that all 419 ticks had the serving cell plus several
   neighbours (8 to 11 cells per answer in most ticks). The cause is not known. A Location switch that was off at the start would explain
   it, because Android hides cell info while Location is off, but this was not confirmed. The 73 %
   indoors is therefore 100 % of the ticks after 09:25:11.
2. **CQI is never reported** on this phone, in either run. `cqi` will always be NULL with
   `DEVICE_DID_NOT_REPORT` on the A72.
3. **RSSI looks capped outdoors.** In 677 of 758 outdoor ticks (89 %) RSSI was exactly −51 dBm,
   the top of the documented range (−113..−51). The real value was probably higher. Store −51 as
   reported, and read it as "−51 or stronger".
4. **`getSignalStrength()` is stale.** Its timestamp was up to 59 s old indoors (median 4.9 s) and
   up to 19 s old outdoors (median 2.0 s). Its RSRP differed from the fresh CellInfo value in 271
   of 419 (B) and 663 of 758 (A) ticks, and its level was 4 while CellInfo's level was 3 in most
   indoor ticks. Fresh CellInfo is the better source for every LTE signal field.
5. **Neighbour cells** never report cell id or TAC, and never report RSSNR or CQI. The app only
   stores serving-cell values, so this does not affect any dictionary field.
6. **Display override vs bandwidths.** The display showed LTE_CA in 573 of 573 ticks indoors and
   745 of 758 outdoors, while `getCellBandwidths()` was empty in all indoor ticks and 72 % of
   outdoor ticks. See S2.
7. **Timing advance** 0 or 1 indoors (0 to 78 m from the antenna) and 0 to 5 outdoors.

## Limits

- One phone only. The method asks for at least two phones from different makers; a second phone is
  still to be run, and its share may differ.
- No 5G available, so the five `nr_*` fields are not verified on any phone.
