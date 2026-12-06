package com.example.fbradioprobe.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface SessionDao {

    @Insert
    void insert(SessionEntity session);

    @Update
    void update(SessionEntity session);

    @Query("SELECT * FROM session WHERE session_id = :sessionId")
    SessionEntity get(String sessionId);

    @Query("SELECT * FROM session ORDER BY started_at DESC")
    List<SessionEntity> all();

    /** Sessions still marked running (e.g. after reboot or process death). */
    @Query("SELECT * FROM session WHERE ended_at IS NULL")
    List<SessionEntity> dangling();

    @Query("DELETE FROM session WHERE session_id = :sessionId")
    int delete(String sessionId);

    @Query("DELETE FROM session")
    int deleteAll();
}
