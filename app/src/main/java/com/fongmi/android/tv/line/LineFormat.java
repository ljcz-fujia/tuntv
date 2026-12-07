package com.fongmi.android.tv.line;

import java.util.Locale;

/**
 * Short human label appended to a line's name in the detail page.
 */
public final class LineFormat {

    private LineFormat() {
    }

    public static String describe(int status, long bytesPerSec, String note) {
        if (status == LineStatus.SKIP) return "网盘";
        if (status == LineStatus.UNSUPPORTED) return note == null || note.isEmpty() ? "不可测" : note;
        if (status == LineStatus.FAILED) {
            String error = note == null ? "" : note.toLowerCase(Locale.ROOT);
            return error.contains("timeout") || error.contains("timed out") || error.contains("超时") ? "超时" : "失效";
        }
        if (bytesPerSec <= 0) return "";
        if (bytesPerSec >= 1024L * 1024L) return String.format(Locale.ROOT, "%.1fM/s", bytesPerSec / 1048576.0);
        return Math.max(1, bytesPerSec / 1024) + "K/s";
    }
}
