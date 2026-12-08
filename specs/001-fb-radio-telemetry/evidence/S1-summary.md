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

## Second phone: Samsung Galaxy S24 Ultra (SM-S928B), Android 17, 5G NSA

Run `S1-SM-S928B-20261208-192927.log`: 19:29:27 to 19:39:36, `END reason=user_stop`, 600 ticks, no
`ERR` lines, no gaps, no empty cell lists. Display override NR_NSA (5G non-standalone) in 599 of
600 ticks; data network type LTE (13) throughout; mobile data. Place: **outdoors** (tester).

| Dictionary field | Source | Share | Range seen |
|---|---|---|---|
| rsrp, rsrq, sinr | serving LTE CellInfo | 100 % | −91..−66 dBm, −20..−11 dB, −9..9 dB |
| cqi | | **0 %** | never reported (same as the A72) |
| rssi | | 100 % | **always −51** (600 of 600): capped, carries no information on this phone |
| timing_advance | | 100 % | 0..5 |
| cell_id, pci, band, frequency | serving LTE CellIdentity | 100 % | 3 cells, PCI 179..198, band [1], EARFCN 500 |
| cell_bandwidths | `getCellBandwidths()` | 34 % non-empty | **`[20000,0]`** in 201 ticks, `[]` in 399, alternating 11 times |
| nr_rsrp, nr_rsrq, nr_sinr | **only in `SignalStrength`** (`CellSignalStrengthNr`) | 100 % (600 of 600) | SS-RSRP −92..−70 dBm, SS-RSRQ −18..−11 dB, SS-SINR 0..29 dB; CSI values never reported |
| nr_pci, nr_frequency | `CellIdentityNr` | **0 %** | no `CellInfoNr` in any of 600 cell lists |

Findings on this phone:

1. **In 5G NSA the NR cell never appears in the cell-info list.** All 5,080 cell entries were LTE.
   The NR signal values exist only in `SignalStrength.getCellSignalStrengths()`, present in every
   tick, and change in 71 % of ticks (306 distinct value sets). NR identity (PCI, NR-ARFCN) is not
   reported by any public API here.
2. **`SignalStrength` is fresher on this phone** than on the A72: age median 0.6 s, 90 % within
   2.0 s, worst 6.8 s (A72: median 4.9 s, worst 59 s indoors). Its LTE RSRP still differed from the
   CellInfo value in 494 of 600 ticks.
3. **A bandwidth entry of 0.** `getCellBandwidths()` gave `[20000,0]`: one 20 MHz LTE carrier plus
   a second entry of 0 kHz, most likely the NR leg with no bandwidth known. Counting entries would
   call this "multiple serving cells"; the entry of 0 is not a real bandwidth.
4. RSSI was −51 dBm in every tick, CQI and `CellIdentityLte.getBandwidth()` never reported:
   the same pattern as the A72.

### S24 indoor run

Run `S1-SM-S928B-20261208-195104.log`: 19:51:04 to 20:01:05, **indoors** (tester),
`END reason=user_stop`, 589 ticks, no `ERR` lines, no gaps, no empty cell lists. NR_NSA in all 589
ticks, data network type LTE, mobile data.

| Dictionary field | Share | Range seen |
|---|---|---|
| rsrp, rsrq, sinr | 100 % | −91..−80 dBm, −17..−12 dB, −5..4 dB |
| cqi | 0 % | never reported |
| rssi | 100 % | −51 in 545 ticks, −53 in 44 (capped almost always) |
| timing_advance | 100 % | 1..3 |
| cell_id, pci, band, frequency | 100 % | one cell all run (PCI 198, band [1], EARFCN 500) |
| cell_bandwidths | **100 % non-empty** | `[20000,20000,10000]` in all 589 ticks (no 0 entry indoors) |
| nr_rsrp, nr_rsrq, nr_sinr (via `SignalStrength`) | 99.5 % (586 of 589); nr_sinr 99 % (583) | SS-RSRP −92..−75 dBm, SS-RSRQ −13..−11 dB, SS-SINR 13..35 dB |
| nr_pci, nr_frequency | **0 %** | no `CellInfoNr` in any of 589 cell lists |

- At 19:51:06, 19:51:44 and 19:58:32 `SignalStrength` had no NR entry (the NR leg dropped
  briefly while the display stayed NR_NSA); in the next tick NR was back without SS-SINR, then
  complete. In these ticks nr_* must be NULL; display NR_NSA alone does not mean NR values exist.
- `SignalStrength` age: median 0.8 s, 90 % within 3.2 s, worst 11.5 s. NR values changed in 59 %
  of ticks.
- The bandwidth array behaved very differently from outdoors: three entries and stable, versus
  `[20000,0]` / empty alternating outdoors.

## Limits

- Two phones, both Samsung. The method asks for two different makers; a non-Samsung phone is still
  to be run.
- 5G seen only as NSA; standalone 5G (NR serving cell in CellInfo) not observed.
