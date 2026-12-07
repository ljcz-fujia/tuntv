package com.fongmi.android.tv.line;

import java.util.function.LongSupplier;

/**
 * Caps one search session: how many detail calls, how many probes, how many
 * bytes and how long. Early stop happens when enough healthy lines are found.
 */
public final class ProbeBudget {

    public record Limits(int maxDetails, int maxProbes, long maxBytes, long deadlineMs) {
        public static Limits defaults() {
            return new Limits(16, 12, 10L * 1024L * 1024L, 12_000L);
        }
    }

    private final Limits limits;
    private final LongSupplier clock;
    private final long startedAt;
    private int details;
    private int probes;
    private long bytes;

    public ProbeBudget() {
        this(Limits.defaults(), System::nanoTime);
    }

    public ProbeBudget(Limits limits, LongSupplier clock) {
        this.limits = limits;
        this.clock = clock;
        this.startedAt = clock.getAsLong();
    }

    public boolean canDetail() {
        return details < limits.maxDetails() && !expired();
    }

    public void usedDetail() {
        details++;
    }

    public boolean canProbe() {
        return probes < limits.maxProbes() && bytes < limits.maxBytes() && !expired();
    }

    public void usedProbe(int sampleBytes) {
        probes++;
        bytes += Math.max(0, sampleBytes);
    }

    public boolean expired() {
        return elapsedMs() >= limits.deadlineMs();
    }

    public long elapsedMs() {
        return Math.max(0, (clock.getAsLong() - startedAt) / 1_000_000L);
    }

    public boolean satisfied(int healthy, long threshold) {
        return healthy >= 3 && threshold > 0;
    }

    public int details() {
        return details;
    }

    public int probes() {
        return probes;
    }

    public long bytes() {
        return bytes;
    }
}
