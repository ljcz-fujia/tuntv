package com.fongmi.android.tv.line;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Ranks measured lines for one title/episode. Auto-selectable, healthy, fast
 * lines come first; blocked lines always sink to the bottom.
 */
public final class LineRanker {

    public record LineScore(String key, int confidence, int status, boolean episodeMatched, boolean blocked, long rate, int ttfbMs, long testedAt) {

        public boolean eligible() {
            return !blocked
                    && status == LineStatus.OK
                    && confidence >= TitleMatcher.AUTO_THRESHOLD
                    && episodeMatched
                    && rate > 0;
        }
    }

    private LineRanker() {
    }

    public static List<LineScore> rank(List<LineScore> items) {
        List<LineScore> result = new ArrayList<>();
        if (items != null) for (LineScore item : items) if (item != null) result.add(item);
        result.sort(LineRanker::compare);
        return result;
    }

    private static int compare(LineScore a, LineScore b) {
        boolean left = a.eligible();
        boolean right = b.eligible();
        if (left != right) return left ? -1 : 1;
        if (left) {
            int rate = Long.compare(b.rate(), a.rate());
            if (rate != 0) return rate;
            int ttfb = Integer.compare(a.ttfbMs(), b.ttfbMs());
            if (ttfb != 0) return ttfb;
            return Long.compare(b.testedAt(), a.testedAt());
        }
        if (a.blocked() != b.blocked()) return a.blocked() ? 1 : -1;
        int status = Integer.compare(statusRank(a.status()), statusRank(b.status()));
        if (status != 0) return status;
        int confidence = Integer.compare(b.confidence(), a.confidence());
        if (confidence != 0) return confidence;
        return Long.compare(b.rate(), a.rate());
    }

    private static int statusRank(int status) {
        return switch (status) {
            case LineStatus.OK -> 0;
            case LineStatus.UNSUPPORTED -> 1;
            case LineStatus.SKIP -> 2;
            default -> 3;
        };
    }

    public static LineScore best(List<LineScore> items) {
        List<LineScore> ranked = rank(items);
        return ranked.isEmpty() || !ranked.get(0).eligible() ? null : ranked.get(0);
    }

    public static boolean sameKey(LineScore a, String key) {
        return a != null && Objects.equals(a.key(), key);
    }
}
