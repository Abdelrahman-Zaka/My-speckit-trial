package com.example.fbradioprobe.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface MeasurementDao {

    @Insert
    void insertAll(List<MeasurementRow> rows);

    @Query("SELECT * FROM measurement_row WHERE session_id = :sessionId ORDER BY timestamp, row_id")
    List<MeasurementRow> rowsForSession(String sessionId);

    @Query("SELECT COUNT(*) FROM measurement_row WHERE session_id = :sessionId")
    int countForSession(String sessionId);

    @Query("SELECT MAX(timestamp) FROM measurement_row WHERE session_id = :sessionId")
    Long lastTimestamp(String sessionId);

    @Query("UPDATE measurement_row SET sync_state = 'EXPORTED' WHERE session_id = :sessionId")
    int markExported(String sessionId);

    @Query("DELETE FROM measurement_row WHERE session_id = :sessionId")
    int deleteForSession(String sessionId);
}
