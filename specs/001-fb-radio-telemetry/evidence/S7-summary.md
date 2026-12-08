# S7 summary: how often cell info really refreshes

**Task**: T027 / T028 | **Phone**: Samsung Galaxy A72 (SM-A725F), Android 14, LTE | **Date**: 2026-12-08

## Run

`S7-SM-A725F-20261208-183058.log`: 18:30:58 to 18:41:08 (10.2 min), `END reason=user_stop`, no `ERR`
lines. Minutes 0 to 5: phone still, on the FbRP Spikes screen. Minutes 5 to 10: Facebook in front
while walking outdoors (tester).

The probe calls `requestCellInfoUpdate()` once per second and logs, for each answer, the callback
delay, the age of the serving cell's timestamp, and whether the timestamp (`ts_chg`) and the values
(`val_chg`) differ from the previous answer. A passive `CellInfoListener` runs alongside.

## Results

| | Minutes 0 to 5 (still) | Minutes 5 to 10 (Facebook, walking) | All |
|---|---|---|---|
| Requests answered | 297 | 306 | 603 of 603, none empty |
| Request spacing | | | 1.007 s median, 1.39 s max |
| Answer delay | 32 ms median, 125 ms max | 26 ms median, 68 ms max | 27 ms median |
| Data age at answer | 0.95 s median, 1.97 s max | 0.98 s median, 1.02 s max | 0.95 s median |
| Answers with a new timestamp | 50 % | 50 % | 50 % |
| Answers with new values | 48 % | 48 % | 48 % |
| Time between value changes | 2.03 s median, 4.1 s max | 2.02 s median, 6.1 s max | 2.02 s median |
| Passive callbacks | 149 (0.50 per request) | 153 (0.50 per request) | 302 |

- Fields that changed: rsrp (255 times), rsrq (184), timing advance (106), rssnr (54).
- A new timestamp without new values happened 10 times; new values without a new timestamp never.
- The serving cell stayed the same (PCI 480, EARFCN 1850) for the whole run, so no handover was
  observed.

## Answer

On this phone the modem refreshes serving-cell values **about every 2 s**, whether the phone is
still or Facebook is in front while walking. A request every 1 s answers in about 30 ms with data
about 1 s old. The passive listener follows the same 2 s rhythm.

For the plan: keep the 1 s tick with `requestCellInfoUpdate()`. It is cheap and catches each 2 s
refresh within about 1 s. At 1 s rows, each radio value will usually appear in 2 consecutive rows;
this is expected and must not be read as a measurement repeated twice. A cell-change event tick is
still useful, but was not exercised here (no handover).
