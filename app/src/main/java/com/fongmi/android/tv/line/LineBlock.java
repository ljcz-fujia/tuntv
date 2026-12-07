package com.fongmi.android.tv.line;

import androidx.annotation.NonNull;
import androidx.room.Entity;

/**
 * A line the user explicitly rejected. Local to this device and never uploaded.
 */
@Entity(tableName = LineBlock.TABLE, primaryKeys = {"siteKey", "vodId", "flag"})
public class LineBlock {

    public static final String TABLE = "line_blocklist";

    @NonNull
    public String siteKey = "";
    @NonNull
    public String vodId = "";
    @NonNull
    public String flag = "";
    public long at;
    public String reason = "";

    public LineBlock() {
    }

    public LineBlock(@NonNull String siteKey, @NonNull String vodId, @NonNull String flag) {
        this.siteKey = siteKey;
        this.vodId = vodId;
        this.flag = flag;
        this.at = System.currentTimeMillis();
    }
}
