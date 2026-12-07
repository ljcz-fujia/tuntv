package com.fongmi.android.tv.db.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.fongmi.android.tv.line.LineProbe;

import java.util.List;

@Dao
public abstract class LineProbeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void save(LineProbe item);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void save(List<LineProbe> items);

    @Query("SELECT * FROM line_probe WHERE siteKey = :siteKey AND vodId = :vodId AND flag = :flag AND episodeKey = :episodeKey LIMIT 1")
    public abstract LineProbe find(String siteKey, String vodId, String flag, String episodeKey);

    @Query("SELECT * FROM line_probe WHERE titleKey = :titleKey AND episodeKey = :episodeKey")
    public abstract List<LineProbe> findByTitle(String titleKey, String episodeKey);

    @Query("SELECT * FROM line_probe ORDER BY testedAt DESC")
    public abstract List<LineProbe> findAll();

    @Query("DELETE FROM line_probe WHERE testedAt < :before")
    public abstract void deleteOlderThan(long before);

    @Query("DELETE FROM line_probe")
    public abstract void deleteAll();
}
