package com.fongmi.android.tv.db.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.fongmi.android.tv.line.LineStat;

import java.util.List;

@Dao
public abstract class LineStatDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void save(LineStat item);

    @Query("SELECT * FROM line_stat WHERE siteKey = :siteKey AND flag = :flag AND slot = :slot LIMIT 1")
    public abstract LineStat find(String siteKey, String flag, int slot);

    @Query("SELECT * FROM line_stat WHERE siteKey = :siteKey")
    public abstract List<LineStat> findBySite(String siteKey);

    @Query("SELECT * FROM line_stat")
    public abstract List<LineStat> findAll();

    @Query("DELETE FROM line_stat WHERE updatedAt < :before")
    public abstract void deleteOlderThan(long before);

    @Query("DELETE FROM line_stat")
    public abstract void deleteAll();
}
