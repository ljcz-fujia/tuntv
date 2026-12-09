package com.fongmi.android.tv.line;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.bean.Flag;
import com.fongmi.android.tv.db.AppDatabase;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Records playback time and network stalls per line/time slot and answers the
 * "which line is steadier right now" question. Writes are buffered in memory
 * and flushed off the main thread.
 */
public final class LineStats {

    private static final int K = 3;
    private static final double HALF_LIFE_DAYS = 14d;
    private static final long PRUNE_DAYS = 30L;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();
    private static final Map<String, Session> SESSIONS = new HashMap<>();

    private static final class Session {
        final String siteKey;
        final String flag;
        final int slot;
        int stalls;
        long playMs;
        long lastStallAt = -1;

        Session(String siteKey, String flag, int slot) {
            this.siteKey = siteKey;
            this.flag = flag;
            this.slot = slot;
        }
    }

    private LineStats() {
    }

    public static int slot() {
        Calendar calendar = Calendar.getInstance();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        if (hour < 8) return 0;
        if (hour < 12) return 1;
        if (hour < 18) return 2;
        return 3;
    }

    public static void play(String siteKey, String flag, long ms) {
        if (ms <= 0 || flag == null || flag.isEmpty()) return;
        synchronized (SESSIONS) {
            session(siteKey, flag).playMs += ms;
        }
    }

    public static void stall(String siteKey, String flag) {
        if (flag == null || flag.isEmpty()) return;
        synchronized (SESSIONS) {
            Session session = session(siteKey, flag);
            session.stalls++;
            session.lastStallAt = System.currentTimeMillis();
        }
    }

    public static void flush() {
        Map<String, Session> copy;
        synchronized (SESSIONS) {
            if (SESSIONS.isEmpty()) return;
            copy = new HashMap<>(SESSIONS);
            SESSIONS.clear();
        }
        WRITER.execute(() -> write(copy));
    }

    public static void flushNow() {
        Map<String, Session> copy;
        synchronized (SESSIONS) {
            if (SESSIONS.isEmpty()) return;
            copy = new HashMap<>(SESSIONS);
            SESSIONS.clear();
        }
        write(copy);
    }

    public static LineRanking.Candidate score(String siteKey, String flag) {
        List<LineStat> rows = AppDatabase.get().getLineStatDao().findBySite(siteKey);
        int slot = slot();
        double totalStalls = 0, totalPlayMs = 0;
        double slotStalls = 0, slotPlayMs = 0;
        long now = System.currentTimeMillis();
        for (LineStat row : rows) {
            if (!flag.equals(row.flag)) continue;
            double decay = decay(now, row.updatedAt);
            double stalls = row.stalls * decay;
            double playMs = row.playMs * decay;
            totalStalls += stalls;
            totalPlayMs += playMs;
            if (row.slot == slot) {
                slotStalls += stalls;
                slotPlayMs += playMs;
            }
        }
        if (totalPlayMs <= 0) return new LineRanking.Candidate(flag, LineRanking.UNKNOWN_RATE, 0, false);
        double globalRate = StallWindow.perMinute(totalStalls, totalPlayMs);
        double slotRate = StallWindow.perMinute(slotStalls, slotPlayMs);
        double score = StallWindow.shrink(slotRate, (long) slotPlayMs, globalRate, K);
        return new LineRanking.Candidate(flag, score, (long) playMs_total(rows, flag, now), true);
    }

    public static Flag bestFlag(String siteKey, List<Flag> flags, Flag current) {
        if (flags == null || flags.isEmpty()) return null;
        flushNow();
        List<LineRanking.Candidate> candidates = new ArrayList<>();
        for (Flag flag : flags) candidates.add(score(siteKey, flag.getFlag()));
        String currentKey = current == null ? "" : current.getFlag();
        LineRanking.Candidate best = LineRanking.best(candidates, currentKey);
        if (best == null) return null;
        for (Flag flag : flags) if (flag.getFlag().equals(best.key())) return flag;
        return null;
    }

    public static void prune() {
        long before = System.currentTimeMillis() - PRUNE_DAYS * 24 * 60 * 60 * 1000L;
        AppDatabase.get().getLineStatDao().deleteOlderThan(before);
    }

    private static Session session(String siteKey, String flag) {
        int slot = slot();
        String key = siteKey + "|" + flag + "|" + slot;
        Session session = SESSIONS.get(key);
        if (session == null) SESSIONS.put(key, session = new Session(siteKey, flag, slot));
        return session;
    }

    private static void write(Map<String, Session> sessions) {
        long now = System.currentTimeMillis();
        for (Session session : sessions.values()) {
            LineStat row = AppDatabase.get().getLineStatDao().find(session.siteKey, session.flag, session.slot);
            if (row == null) row = new LineStat(session.siteKey, session.flag, session.slot);
            row.stalls += session.stalls;
            row.playMs += session.playMs;
            if (session.lastStallAt > row.lastStallAt) row.lastStallAt = session.lastStallAt;
            row.updatedAt = now;
            AppDatabase.get().getLineStatDao().save(row);
        }
    }

    private static double decay(long now, long updatedAt) {
        if (updatedAt <= 0) return 1d;
        double days = Math.max(0d, (now - updatedAt) / 86400000d);
        return Math.pow(0.5d, days / HALF_LIFE_DAYS);
    }

    private static long playMs_total(List<LineStat> rows, String flag, long now) {
        double total = 0;
        for (LineStat row : rows) if (flag.equals(row.flag)) total += row.playMs * decay(now, row.updatedAt);
        return (long) total;
    }
}
