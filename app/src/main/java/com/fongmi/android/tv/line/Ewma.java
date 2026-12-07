package com.fongmi.android.tv.line;

/**
 * Exponentially weighted moving average for throughput samples. Keeps a single
 * bad or unusually good measurement from taking over the ranking.
 */
public final class Ewma {

    public static final double DEFAULT_WEIGHT = 0.6d;

    private Ewma() {
    }

    public static long update(long previous, long sample, double weight) {
        if (sample <= 0) return Math.max(0, previous);
        if (previous <= 0) return sample;
        double w = Math.max(0d, Math.min(1d, weight));
        return Math.round(previous * (1d - w) + sample * w);
    }
}
