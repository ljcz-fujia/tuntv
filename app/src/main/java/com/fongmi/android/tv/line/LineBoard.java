package com.fongmi.android.tv.line;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory state the UI observes while probes stream in. Keyed by site + flag
 * so a re-probe replaces the row instead of adding a duplicate.
 */
public final class LineBoard {

    public record Entry(String key, String siteKey, String flag, String episodeKey, int confidence, int status, boolean episodeMatched, boolean blocked, long rate, int ttfbMs, long testedAt, String note) {
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public void upsert(Entry entry) {
        if (entry != null) entries.put(entry.key(), entry);
    }

    public Collection<Entry> entries() {
        return entries.values();
    }

    public List<Entry> ranked() {
        List<LineRanker.LineScore> scores = new ArrayList<>();
        for (Entry entry : entries.values()) {
            scores.add(new LineRanker.LineScore(entry.key(), entry.confidence(), entry.status(), entry.episodeMatched(), entry.blocked(), entry.rate(), entry.ttfbMs(), entry.testedAt()));
        }
        List<LineRanker.LineScore> sorted = LineRanker.rank(scores);
        List<Entry> result = new ArrayList<>(sorted.size());
        for (LineRanker.LineScore score : sorted) {
            Entry entry = entries.get(score.key());
            if (entry != null) result.add(entry);
        }
        return result;
    }

    public Entry best() {
        List<Entry> ranked = ranked();
        return ranked.isEmpty() || !isEligible(ranked.get(0)) ? null : ranked.get(0);
    }

    public int healthy(long threshold) {
        int count = 0;
        for (Entry entry : entries.values()) {
            if (entry.status() == LineStatus.OK && entry.rate() >= threshold && !entry.blocked() && entry.confidence() >= TitleMatcher.AUTO_THRESHOLD) count++;
        }
        return count;
    }

    public int size() {
        return entries.size();
    }

    private boolean isEligible(Entry entry) {
        return !entry.blocked()
                && entry.status() == LineStatus.OK
                && entry.episodeMatched()
                && entry.confidence() >= TitleMatcher.AUTO_THRESHOLD
                && entry.rate() > 0;
    }
}
