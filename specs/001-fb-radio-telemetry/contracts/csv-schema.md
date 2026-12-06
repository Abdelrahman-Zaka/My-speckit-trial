# Contract: CSV Export and Data-Availability Report (schema_version 1)

## Files

Export writes two documents through the Storage Access Framework (the tester picks the location):

- `fbradioprobe_<session_id>.csv` – one line per `MeasurementRow` of the session.
- `fbradioprobe_<session_id>_availability.md` – the data-availability report.

## CSV format

- Encoding UTF-8 without BOM; line separator `\r\n` (RFC 4180); separator `,`.
- First line is a comment-free header with the 50 column names in the order of
  [data-dictionary.md](data-dictionary.md) (44 dictionary columns, then `transport`,
  `null_reasons`, `watch_duration_basis`, `schema_version`, `earfcn`, `nrarfcn`). No column is ever
  omitted, even if NULL in every row.
- NULL is an empty field. A value of 0 always means a measured zero.
- Fields containing `,`, `"` or line breaks are quoted with `"` and inner quotes doubled
  (`null_reasons` JSON and `cell_bandwidths` are always quoted).
- Booleans: `true` / `false`. Enums: values as listed in [data-model.md](../data-model.md)
  (`bitrate_source` and `bitrate_confidence` lower-case).
- Timestamps: integer UTC epoch milliseconds. Decimals: `.` separator, locale-independent,
  `lat`/`lon` 6 decimals, MHz 1 decimal, kbps 1 decimal, seconds 1 decimal.
- Rows ordered by `timestamp`, then `row_id`.

## Availability report format (Markdown)

```text
# FbRadioProbe data availability – session <session_id>
Device: <device_model>, <os_version> · Rows: <n> · Start/End (UTC): <iso> / <iso>
Interval: <ms> ms · Expected rows: <duration/interval> · Captured: <n> (<pct> %)

| # | Field | Class | Non-NULL rows | Non-NULL % | Most frequent null reason |
|---|-------|-------|---------------|------------|---------------------------|
| 1 | timestamp | DIRECT | 600 | 100.0 | – |
| 5 | reel_number | NOT_COLLECTABLE | 0 | 0.0 | NOT_COLLECTABLE_NON_ROOT (not collectable on a non-rooted phone) |
| 31 | ca_flag | DERIVED_OR_ESTIMATED | … | … | … |
...

Notes:
- ca_flag means "reported multiple serving cells"; it cannot show whether carrier aggregation is in use.
- estimated_bitrate_kbps is a network data-rate estimate, not the player's bitrate.
```

- One table line per dictionary field, all 44, in dictionary order.
- Percentages computed over all rows of the session, 1 decimal; counts must equal a recount of the
  CSV (SC-003).

## Post-export state

After both documents are written successfully, every row of the session gets `sync_state` =
EXPORTED. A failed write leaves rows PENDING.
