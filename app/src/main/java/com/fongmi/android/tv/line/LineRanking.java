package com.fongmi.android.tv.line;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure ranking of line candidates by stall rate. Unknown lines get a moderate
 * prior so they are tried after known-good lines and before known-bad ones.
 */
public final class LineRanking {

    public static final double UNKNOWN_RATE = 0.5d;

    public record Candidate(String key, double rate, long playMs, boolean known) {
    }

    private LineRanking() {
    }

    public static Candidate best(List<Candidate> candidates, String currentKey) {
        if (candidates == null || candidates.isEmpty()) return null;
        Candidate current = null;
        Candidate best = null;
        for (Candidate candidate : candidates) {
            if (candidate.key().equals(currentKey)) current = candidate;
            if (best == null || rank(candidate) < rank(best)) best = candidate;
        }
        if (best == null || best.key().equals(currentKey)) return null;
        if (current == null) return best;
        if (current.known() && best.rate() >= current.rate()) return null;
        if (!current.known() && !best.known()) return null;
        return best;
    }

    public static double rank(Candidate candidate) {
        return candidate.known() ? candidate.rate() : UNKNOWN_RATE;
    }

    public static List<Candidate> sort(List<Candidate> candidates) {
        List<Candidate> result = new ArrayList<>(candidates);
        result.sort((a, b) -> Double.compare(rank(a), rank(b)));
        return result;
    }
}
