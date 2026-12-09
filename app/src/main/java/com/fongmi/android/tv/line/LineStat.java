package com.fongmi.android.tv.line;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;

/**
 * Stall performance of one line in one time slot. Global stats are the sum of
 * the four slot rows, so there is no second table.
 */
@Entity(tableName = LineStat.TABLE, primaryKeys = {"siteKey", "flag", "slot"})
public class LineStat {

    public static final String TABLE = "line_stat";
    public static final int SLOTS = 4;

    @NonNull
    public String siteKey = "";
    @NonNull
    public String flag = "";
    public int slot;
    public int stalls;
    public long playMs;
    public long lastStallAt;
    public long updatedAt;

    public LineStat() {
    }

    @Ignore
    public LineStat(@NonNull String siteKey, @NonNull String flag, int slot) {
        this.siteKey = siteKey;
        this.flag = flag;
        this.slot = slot;
    }
}
