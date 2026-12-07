package com.fongmi.android.tv.line;

import androidx.annotation.NonNull;
import androidx.room.Entity;

/**
 * One measured line for one episode. Keyed by site + title + flag + episode so a
 * re-test replaces the previous sample instead of stacking rows.
 */
@Entity(tableName = LineProbe.TABLE, primaryKeys = {"siteKey", "vodId", "flag", "episodeKey"})
public class LineProbe {

    public static final String TABLE = "line_probe";

    public static final int OK = LineStatus.OK;
    public static final int FAILED = LineStatus.FAILED;
    public static final int UNSUPPORTED = LineStatus.UNSUPPORTED;
    public static final int SKIP = LineStatus.SKIP;

    @NonNull
    public String siteKey = "";
    @NonNull
    public String vodId = "";
    @NonNull
    public String flag = "";
    @NonNull
    public String episodeKey = "";

    public String titleKey = "";
    public int confidence;
    public int status = FAILED;
    public int ttfbMs;
    public long bytesPerSec;
    public long ewmaBytesPerSec;
    public int sampleBytes;
    public long testedAt;
    public String note = "";

    public LineProbe() {
    }

    public LineProbe(@NonNull String siteKey, @NonNull String vodId, @NonNull String flag, @NonNull String episodeKey) {
        this.siteKey = siteKey;
        this.vodId = vodId;
        this.flag = flag;
        this.episodeKey = episodeKey;
    }

    public boolean isOk() {
        return status == OK && bytesPerSec > 0;
    }

    public boolean isFresh(long now, long successTtl, long failureTtl) {
        long ttl = status == OK ? successTtl : failureTtl;
        return testedAt > 0 && now - testedAt <= ttl;
    }

    public long rate() {
        return ewmaBytesPerSec > 0 ? ewmaBytesPerSec : bytesPerSec;
    }
}
