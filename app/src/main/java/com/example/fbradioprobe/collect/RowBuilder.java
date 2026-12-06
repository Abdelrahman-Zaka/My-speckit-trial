package com.example.fbradioprobe.collect;

import com.example.fbradioprobe.data.DataDictionary;
import com.example.fbradioprobe.data.MeasurementRow;
import com.example.fbradioprobe.data.enums.NullReason;
import com.example.fbradioprobe.data.enums.Transport;
import com.example.fbradioprobe.data.enums.WatchDurationBasis;
import com.example.fbradioprobe.export.JsonMini;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Builds a {@link MeasurementRow} and enforces data-model.md validation rules:
 * V1 – every NULL dictionary column has exactly one reason;
 * V2 – NOT COLLECTABLE columns are always NULL with NOT_COLLECTABLE_NON_ROOT and cannot be set.
 * Columns that are never NULL (timestamp, bitrate_source, ca_source, session_id, device_model,
 * os_version, sync_state) must receive a value.
 */
public final class RowBuilder {

    static final Set<String> NEVER_NULL = Set.of("timestamp", "bitrate_source", "ca_source",
            "session_id", "device_model", "os_version", "sync_state");

    private final Map<String, Object> values = new HashMap<>();
    private final Map<String, NullReason> reasons = new HashMap<>();
    private Transport transport = Transport.NONE;
    private WatchDurationBasis watchDurationBasis = WatchDurationBasis.NONE;
    private Integer earfcn;
    private Integer nrarfcn;

    public RowBuilder() {
        for (DataDictionary.Field f : DataDictionary.FIELDS) {
            if (f.isNotCollectable()) {
                reasons.put(f.column, NullReason.NOT_COLLECTABLE_NON_ROOT);
            }
        }
    }

    public RowBuilder set(String column, Object value) {
        DataDictionary.Field f = field(column);
        if (f.isNotCollectable()) {
            throw new IllegalStateException(column + " is NOT_COLLECTABLE and cannot be set");
        }
        if (value == null) {
            throw new IllegalArgumentException("Use setNull(" + column + ", reason) for NULL");
        }
        if (value instanceof Enum) {
            value = ((Enum<?>) value).name();
        }
        reasons.remove(column);
        values.put(column, value);
        return this;
    }

    public RowBuilder setNull(String column, NullReason reason) {
        DataDictionary.Field f = field(column);
        if (reason == null) {
            throw new IllegalArgumentException("A NULL needs a reason: " + column);
        }
        if (NEVER_NULL.contains(column)) {
            throw new IllegalArgumentException(column + " is never NULL");
        }
        if (f.isNotCollectable() && reason != NullReason.NOT_COLLECTABLE_NON_ROOT) {
            throw new IllegalStateException(column + " must use NOT_COLLECTABLE_NON_ROOT");
        }
        values.remove(column);
        reasons.put(column, reason);
        return this;
    }

    public RowBuilder put(String column, NullableValue<?> v) {
        return v.isPresent() ? set(column, v.value()) : setNull(column, v.reason());
    }

    public RowBuilder transport(Transport t) {
        this.transport = t;
        return this;
    }

    public RowBuilder watchDurationBasis(WatchDurationBasis b) {
        this.watchDurationBasis = b;
        return this;
    }

    public RowBuilder earfcn(Integer raw) {
        this.earfcn = raw;
        return this;
    }

    public RowBuilder nrarfcn(Integer raw) {
        this.nrarfcn = raw;
        return this;
    }

    /** Validates V1/V2 and returns the row. */
    public MeasurementRow build() {
        Map<String, String> nullReasons = new LinkedHashMap<>();
        MeasurementRow row = new MeasurementRow();
        for (DataDictionary.Field f : DataDictionary.FIELDS) {
            boolean hasValue = values.containsKey(f.column);
            boolean hasReason = reasons.containsKey(f.column);
            if (hasValue == hasReason) {
                throw new IllegalStateException("Column " + f.column
                        + (hasValue ? " has both a value and a reason" : " has neither value nor reason"));
            }
            if (hasValue) {
                assign(row, f.column, values.get(f.column));
            } else {
                nullReasons.put(f.column, reasons.get(f.column).name());
            }
        }
        row.nullReasons = JsonMini.write(nullReasons);
        row.transport = transport.name();
        row.watchDurationBasis = watchDurationBasis.name();
        row.schemaVersion = DataDictionary.SCHEMA_VERSION;
        row.earfcn = earfcn;
        row.nrarfcn = nrarfcn;
        return row;
    }

    private static DataDictionary.Field field(String column) {
        DataDictionary.Field f = DataDictionary.byColumn(column);
        if (f == null) {
            throw new IllegalArgumentException("Not a dictionary column: " + column);
        }
        return f;
    }

    private static void assign(MeasurementRow r, String column, Object v) {
        switch (column) {
            case "timestamp": r.timestamp = (Long) v; break;
            case "segment_start_timestamp": r.segmentStartTimestamp = (Long) v; break;
            case "lat": r.lat = (Double) v; break;
            case "lon": r.lon = (Double) v; break;
            case "watch_duration_s": r.watchDurationS = (Double) v; break;
            case "cdn_host": r.cdnHost = (String) v; break;
            case "estimated_bitrate_kbps": r.estimatedBitrateKbps = (Double) v; break;
            case "bitrate_source": r.bitrateSource = (String) v; break;
            case "bitrate_confidence": r.bitrateConfidence = (String) v; break;
            case "operator": r.operator = (String) v; break;
            case "network_type": r.networkType = (String) v; break;
            case "rsrp": r.rsrp = (Integer) v; break;
            case "rsrq": r.rsrq = (Integer) v; break;
            case "sinr": r.sinr = (Integer) v; break;
            case "cqi": r.cqi = (Integer) v; break;
            case "signal_level": r.signalLevel = (Integer) v; break;
            case "timing_advance": r.timingAdvance = (Integer) v; break;
            case "est_cell_distance": r.estCellDistance = (Double) v; break;
            case "rssi": r.rssi = (Integer) v; break;
            case "cell_id": r.cellId = (Long) v; break;
            case "pci": r.pci = (Integer) v; break;
            case "band": r.band = (String) v; break;
            case "frequency": r.frequency = (Double) v; break;
            case "ca_flag": r.caFlag = (Boolean) v; break;
            case "ca_source": r.caSource = (String) v; break;
            case "cell_bandwidths": r.cellBandwidths = (String) v; break;
            case "nr_rsrp": r.nrRsrp = (Integer) v; break;
            case "nr_rsrq": r.nrRsrq = (Integer) v; break;
            case "nr_sinr": r.nrSinr = (Integer) v; break;
            case "nr_pci": r.nrPci = (Integer) v; break;
            case "nr_frequency": r.nrFrequency = (Double) v; break;
            case "app_foreground": r.appForeground = (Boolean) v; break;
            case "session_id": r.sessionId = (String) v; break;
            case "device_model": r.deviceModel = (String) v; break;
            case "os_version": r.osVersion = (String) v; break;
            case "battery_pct": r.batteryPct = (Integer) v; break;
            case "sync_state": r.syncState = (String) v; break;
            default:
                throw new IllegalArgumentException("No assignable column: " + column);
        }
    }
}
