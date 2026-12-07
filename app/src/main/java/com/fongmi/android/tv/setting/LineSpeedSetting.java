package com.fongmi.android.tv.setting;

import com.github.catvod.utils.Prefers;

/**
 * User-tunable knobs for line probing. Values are clamped on read so a bad
 * preference can never make the probe unbounded.
 */
public class LineSpeedSetting {

    public static final long KB = 1024L;
    public static final long MB = 1024L * KB;

    public static final long DEFAULT_QUICK_SAMPLE = 512L * KB;
    public static final long DEFAULT_CONFIRM_SAMPLE = 1536L * KB;
    public static final int DEFAULT_CONCURRENCY = 3;
    public static final long DEFAULT_SUCCESS_TTL = 30L * 60L * 1000L;
    public static final long DEFAULT_FAILURE_TTL = 3L * 60L * 1000L;
    public static final long DEFAULT_TOTAL_TRAFFIC = 10L * MB;

    private static final String ENABLED = "line_speed_enabled";
    private static final String AUTO_SELECT = "line_auto_select";
    private static final String STALL_SWITCH = "line_stall_switch";
    private static final String QUICK_SAMPLE = "line_quick_sample";
    private static final String CONFIRM_SAMPLE = "line_confirm_sample";
    private static final String CONCURRENCY = "line_concurrency";
    private static final String SUCCESS_TTL = "line_success_ttl";
    private static final String FAILURE_TTL = "line_failure_ttl";
    private static final String TOTAL_TRAFFIC = "line_total_traffic";

    public static boolean isEnabled() {
        return Prefers.getBoolean(ENABLED, true);
    }

    public static void putEnabled(boolean enabled) {
        Prefers.put(ENABLED, enabled);
    }

    public static boolean isAutoSelect() {
        return Prefers.getBoolean(AUTO_SELECT, true);
    }

    public static void putAutoSelect(boolean enabled) {
        Prefers.put(AUTO_SELECT, enabled);
    }

    public static boolean isStallSwitch() {
        return Prefers.getBoolean(STALL_SWITCH, true);
    }

    public static void putStallSwitch(boolean enabled) {
        Prefers.put(STALL_SWITCH, enabled);
    }

    public static long getQuickSample() {
        return clamp(Prefers.getLong(QUICK_SAMPLE, DEFAULT_QUICK_SAMPLE), 64L * KB, 4L * MB);
    }

    public static void putQuickSample(long bytes) {
        Prefers.put(QUICK_SAMPLE, clamp(bytes, 64L * KB, 4L * MB));
    }

    public static long getConfirmSample() {
        return clamp(Prefers.getLong(CONFIRM_SAMPLE, DEFAULT_CONFIRM_SAMPLE), 256L * KB, 8L * MB);
    }

    public static void putConfirmSample(long bytes) {
        Prefers.put(CONFIRM_SAMPLE, clamp(bytes, 256L * KB, 8L * MB));
    }

    public static int getConcurrency() {
        return (int) clamp(Prefers.getInt(CONCURRENCY, DEFAULT_CONCURRENCY), 1, 4);
    }

    public static void putConcurrency(int value) {
        Prefers.put(CONCURRENCY, (int) clamp(value, 1, 4));
    }

    public static long getSuccessTtl() {
        return clamp(Prefers.getLong(SUCCESS_TTL, DEFAULT_SUCCESS_TTL), 60L * 1000L, 12L * 60L * 60L * 1000L);
    }

    public static void putSuccessTtl(long millis) {
        Prefers.put(SUCCESS_TTL, clamp(millis, 60L * 1000L, 12L * 60L * 60L * 1000L));
    }

    public static long getFailureTtl() {
        return clamp(Prefers.getLong(FAILURE_TTL, DEFAULT_FAILURE_TTL), 30L * 1000L, 30L * 60L * 1000L);
    }

    public static void putFailureTtl(long millis) {
        Prefers.put(FAILURE_TTL, clamp(millis, 30L * 1000L, 30L * 60L * 1000L));
    }

    public static long getTotalTraffic() {
        return clamp(Prefers.getLong(TOTAL_TRAFFIC, DEFAULT_TOTAL_TRAFFIC), 1L * MB, 50L * MB);
    }

    public static void putTotalTraffic(long bytes) {
        Prefers.put(TOTAL_TRAFFIC, clamp(bytes, 1L * MB, 50L * MB));
    }

    public static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }
}
