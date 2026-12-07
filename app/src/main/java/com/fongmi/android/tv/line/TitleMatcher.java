package com.fongmi.android.tv.line;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Explains why a candidate is (or is not) the same title the user asked for.
 * Scores are intentionally coarse: they gate auto-selection, they are not a
 * truth oracle. The user can always reject a line.
 */
public final class TitleMatcher {

    public static final int AUTO_THRESHOLD = 70;
    public static final int POSSIBLE_THRESHOLD = 50;

    private TitleMatcher() {
    }

    public static int score(TitleMeta seed, TitleMeta candidate, boolean episodeMatched) {
        if (seed == null || candidate == null) return 0;
        String wanted = TitleNormalizer.normalize(seed.name());
        String actual = TitleNormalizer.normalize(candidate.name());
        if (wanted.isEmpty() || actual.isEmpty()) return 0;

        int score = 0;
        if (wanted.equals(actual)) score += 40;
        else if (actual.contains(wanted) || wanted.contains(actual)) score += 25;
        else return 0;

        score += yearScore(seed.year(), candidate.year());
        if (castOverlap(seed.cast(), candidate.cast()) || castOverlap(seed.director(), candidate.director())) score += 15;
        if (!seed.type().isEmpty() && seed.type().equalsIgnoreCase(candidate.type())) score += 5;
        if (episodeMatched) score += 25;
        return Math.max(0, Math.min(100, score));
    }

    public static boolean isAutoSelectable(int score) {
        return score >= AUTO_THRESHOLD;
    }

    public static boolean isPossible(int score) {
        return score >= POSSIBLE_THRESHOLD;
    }

    private static int yearScore(String seedYear, String candidateYear) {
        String a = TitleNormalizer.normalizeYear(seedYear);
        String b = TitleNormalizer.normalizeYear(candidateYear);
        if (a.isEmpty() || b.isEmpty()) return 0;
        int diff = Math.abs(Integer.parseInt(a) - Integer.parseInt(b));
        if (diff == 0) return 20;
        if (diff == 1) return 12;
        if (diff > 2) return -30;
        return 0;
    }

    private static boolean castOverlap(String a, String b) {
        Set<String> left = tokens(a);
        if (left.isEmpty()) return false;
        for (String token : tokens(b)) if (left.contains(token)) return true;
        return false;
    }

    private static Set<String> tokens(String raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw == null) return result;
        for (String part : raw.split("[,，/、|;；\\s]+")) {
            String token = TitleNormalizer.normalize(part).toLowerCase(Locale.ROOT);
            if (token.length() >= 2) result.add(token);
        }
        return result;
    }
}
