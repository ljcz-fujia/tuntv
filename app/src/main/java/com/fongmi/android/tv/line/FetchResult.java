package com.fongmi.android.tv.line;

/**
 * Raw result of one limited HTTP read. {@code text} only carries a bounded
 * prefix, enough to recognise a playlist; it is never the full body.
 */
public record FetchResult(int code, long ttfbMs, long elapsedMs, int bytes, String text, String finalUrl, String contentType, String error) {

    public boolean ok() {
        return error == null && code >= 200 && code < 300 && bytes > 0;
    }

    public static FetchResult failed(long ttfbMs, long elapsedMs, int code, String error) {
        return new FetchResult(code, ttfbMs, elapsedMs, 0, "", "", "", error);
    }
}
