package com.fongmi.android.tv.line;

import com.fongmi.android.tv.db.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * Local-only rejection list. Reading it into a {@link Blocklist} keeps the
 * ranking code free of Room.
 */
public final class LineBlockStore {

    private LineBlockStore() {
    }

    public static Blocklist load() {
        List<String> keys = new ArrayList<>();
        for (LineBlock block : AppDatabase.get().getLineBlockDao().findAll()) keys.add(Blocklist.key(block.siteKey, block.vodId, block.flag));
        return new Blocklist(keys);
    }

    public static void add(PlannedLine line, String reason) {
        if (line == null) return;
        add(line.siteKey(), line.vodId(), line.flag(), reason);
    }

    public static void add(String siteKey, String vodId, String flag, String reason) {
        LineBlock block = new LineBlock(siteKey, vodId, flag);
        block.at = System.currentTimeMillis();
        block.reason = reason == null ? "" : reason;
        AppDatabase.get().getLineBlockDao().save(block);
    }

    public static void remove(String siteKey, String vodId, String flag) {
        AppDatabase.get().getLineBlockDao().delete(siteKey, vodId, flag);
    }

    public static void clear() {
        AppDatabase.get().getLineBlockDao().deleteAll();
    }
}
