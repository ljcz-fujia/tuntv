package com.fongmi.android.tv.line;

/**
 * Result of probing one line. Mirrors what the UI needs: a status, a latency, a
 * throughput and an optional playlist duration for the sanity check.
 */
public record ProbeOutcome(int status, int ttfbMs, long bytesPerSec, int sampleBytes, String note, long durationMs, long hlsDurationMs) {

    public boolean ok() {
        return status == LineStatus.OK && bytesPerSec > 0;
    }

    public static ProbeOutcome of(int status, String note) {
        return new ProbeOutcome(status, 0, 0, 0, note == null ? "" : note, 0, -1);
    }

    public static ProbeOutcome failed(String note) {
        return of(LineStatus.FAILED, note);
    }
}
