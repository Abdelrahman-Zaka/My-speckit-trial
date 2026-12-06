package com.example.fbradioprobe.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * One sample (data-model.md, Entity: MeasurementRow): the 44 dictionary columns in dictionary
 * order followed by the 6 supporting columns. Nullable columns are boxed types; every NULL
 * dictionary value has exactly one reason in {@link #nullReasons} (validation rule V1).
 * Build instances through {@link com.example.fbradioprobe.collect.RowBuilder}.
 */
@Entity(tableName = "measurement_row",
        foreignKeys = @ForeignKey(entity = SessionEntity.class, parentColumns = "session_id",
                childColumns = "session_id", onDelete = ForeignKey.CASCADE),
        indices = {@Index(value = {"session_id", "timestamp"})})
public class MeasurementRow {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "row_id")
    public long rowId;

    // 1-4
    @ColumnInfo(name = "timestamp") public long timestamp;
    @ColumnInfo(name = "segment_start_timestamp") public Long segmentStartTimestamp;
    @ColumnInfo(name = "lat") public Double lat;
    @ColumnInfo(name = "lon") public Double lon;
    // 5-13
    @ColumnInfo(name = "reel_number") public Integer reelNumber;
    @ColumnInfo(name = "reel_duration") public Double reelDuration;
    @ColumnInfo(name = "watch_duration_s") public Double watchDurationS;
    @ColumnInfo(name = "current_quality_label") public String currentQualityLabel;
    @ColumnInfo(name = "buffer_health_s") public Double bufferHealthS;
    @ColumnInfo(name = "max_resolution") public String maxResolution;
    @ColumnInfo(name = "reel_url") public String reelUrl;
    @ColumnInfo(name = "cdn_host") public String cdnHost;
    @ColumnInfo(name = "playing_bitrate_kbps") public Double playingBitrateKbps;
    // 14-16
    @ColumnInfo(name = "estimated_bitrate_kbps") public Double estimatedBitrateKbps;
    @NonNull @ColumnInfo(name = "bitrate_source") public String bitrateSource = "NONE";
    @ColumnInfo(name = "bitrate_confidence") public String bitrateConfidence;
    // 17-30
    @ColumnInfo(name = "operator") public String operator;
    @ColumnInfo(name = "network_type") public String networkType;
    @ColumnInfo(name = "rsrp") public Integer rsrp;
    @ColumnInfo(name = "rsrq") public Integer rsrq;
    @ColumnInfo(name = "sinr") public Integer sinr;
    @ColumnInfo(name = "cqi") public Integer cqi;
    @ColumnInfo(name = "signal_level") public Integer signalLevel;
    @ColumnInfo(name = "timing_advance") public Integer timingAdvance;
    @ColumnInfo(name = "est_cell_distance") public Double estCellDistance;
    @ColumnInfo(name = "rssi") public Integer rssi;
    @ColumnInfo(name = "cell_id") public Long cellId;
    @ColumnInfo(name = "pci") public Integer pci;
    @ColumnInfo(name = "band") public String band;
    @ColumnInfo(name = "frequency") public Double frequency;
    // 31-33
    @ColumnInfo(name = "ca_flag") public Boolean caFlag;
    @NonNull @ColumnInfo(name = "ca_source") public String caSource = "NONE";
    @ColumnInfo(name = "cell_bandwidths") public String cellBandwidths;
    // 34-38
    @ColumnInfo(name = "nr_rsrp") public Integer nrRsrp;
    @ColumnInfo(name = "nr_rsrq") public Integer nrRsrq;
    @ColumnInfo(name = "nr_sinr") public Integer nrSinr;
    @ColumnInfo(name = "nr_pci") public Integer nrPci;
    @ColumnInfo(name = "nr_frequency") public Double nrFrequency;
    // 39-44
    @ColumnInfo(name = "app_foreground") public Boolean appForeground;
    @NonNull @ColumnInfo(name = "session_id") public String sessionId = "";
    @NonNull @ColumnInfo(name = "device_model") public String deviceModel = "";
    @NonNull @ColumnInfo(name = "os_version") public String osVersion = "";
    @ColumnInfo(name = "battery_pct") public Integer batteryPct;
    @NonNull @ColumnInfo(name = "sync_state") public String syncState = "PENDING";
    // Supporting S1-S6
    @NonNull @ColumnInfo(name = "transport") public String transport = "NONE";
    @NonNull @ColumnInfo(name = "null_reasons") public String nullReasons = "{}";
    @NonNull @ColumnInfo(name = "watch_duration_basis") public String watchDurationBasis = "NONE";
    @ColumnInfo(name = "schema_version") public int schemaVersion = DataDictionary.SCHEMA_VERSION;
    @ColumnInfo(name = "earfcn") public Integer earfcn;
    @ColumnInfo(name = "nrarfcn") public Integer nrarfcn;
}
