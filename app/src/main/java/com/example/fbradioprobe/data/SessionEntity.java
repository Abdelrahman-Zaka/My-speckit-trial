package com.example.fbradioprobe.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** One recording session (data-model.md, Entity: SessionEntity). */
@Entity(tableName = "session")
public class SessionEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "session_id")
    public String sessionId = "";

    /** UTC epoch ms. */
    @ColumnInfo(name = "started_at")
    public long startedAt;

    /** UTC epoch ms; NULL while the session is running. */
    @ColumnInfo(name = "ended_at")
    public Long endedAt;

    /** {@link com.example.fbradioprobe.data.enums.EndReason} name; NULL while running. */
    @ColumnInfo(name = "end_reason")
    public String endReason;

    @ColumnInfo(name = "sampling_interval_ms")
    public int samplingIntervalMs = 1000;

    @NonNull
    @ColumnInfo(name = "device_model")
    public String deviceModel = "";

    @NonNull
    @ColumnInfo(name = "os_version")
    public String osVersion = "";

    @ColumnInfo(name = "schema_version")
    public int schemaVersion = DataDictionary.SCHEMA_VERSION;
}
