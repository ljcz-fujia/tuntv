package com.fongmi.android.tv.line;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Counts network stall cycles in a sliding window of actual playback time.
 * Pure logic so the 2-minute / 3-stall rule can be unit tested.
 */
public final class StallWindow {

    public static final long WINDOW_MS = 2L * 60L * 1000L;
    public static final int THRESHOLD = 3;

    private final Deque<Long> stalls = new ArrayDeque<>();
    private long playbackMs;

    public void advance(long ms) {
        if (ms > 0) playbackMs += ms;
        prune();
    }

    public void stall() {
        stalls.addLast(playbackMs);
        prune();
    }

    public void reset() {
        stalls.clear();
    }

    public int count() {
        prune();
        return stalls.size();
    }

    public boolean shouldSwitch() {
        return count() >= THRESHOLD;
    }

    public long playbackMs() {
        return playbackMs;
    }

    private void prune() {
        long min = playbackMs - WINDOW_MS;
        while (!stalls.isEmpty() && stalls.peekFirst() < min) stalls.removeFirst();
    }

    public static double perMinute(double stalls, double playMs) {
        if (stalls <= 0 || playMs <= 0) return 0d;
        return stalls * 60000d / playMs;
    }

    public static double shrink(double slotRate, long slotPlayMs, double globalRate, int k) {
        double minutes = Math.max(0d, slotPlayMs / 60000d);
        return (slotRate * minutes + k * globalRate) / (minutes + k);
    }

    public static java.util.List<Long> snapshot() {
        return new ArrayList<>();
    }
}
