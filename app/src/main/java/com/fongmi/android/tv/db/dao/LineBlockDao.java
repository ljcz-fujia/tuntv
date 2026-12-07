package com.fongmi.android.tv.db.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.fongmi.android.tv.line.LineBlock;

import java.util.List;

@Dao
public abstract class LineBlockDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void save(LineBlock item);

    @Query("SELECT EXISTS(SELECT 1 FROM line_blocklist WHERE siteKey = :siteKey AND vodId = :vodId AND flag = :flag)")
    public abstract boolean exists(String siteKey, String vodId, String flag);

    @Query("SELECT * FROM line_blocklist")
    public abstract List<LineBlock> findAll();

    @Query("DELETE FROM line_blocklist WHERE siteKey = :siteKey AND vodId = :vodId AND flag = :flag")
    public abstract void delete(String siteKey, String vodId, String flag);

    @Query("DELETE FROM line_blocklist")
    public abstract void deleteAll();
}
