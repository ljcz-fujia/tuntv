package com.fongmi.android.tv.line;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Turns site results and their flags into probe candidates. A line is kept only
 * when the title is related and the requested episode really exists on it.
 */
public final class CandidatePlanner {

    private CandidatePlanner() {
    }

    public static List<PlannedLine> plan(TitleMeta seed, String wantedEpisode, int wantedNumber, List<CandidateInput> inputs) {
        List<PlannedLine> result = new ArrayList<>();
        if (seed == null || inputs == null) return result;
        for (CandidateInput input : inputs) {
            if (input == null || input.candidate() == null) continue;
            CandidateRef ref = input.candidate();
            for (LineRef line : input.lines()) {
                int index = EpisodeMatcher.find(line.episodes(), wantedEpisode, wantedNumber);
                if (index < 0) continue;
                int confidence = TitleMatcher.score(seed, ref.meta(), true);
                if (confidence <= 0) continue;
                EpisodeRef episode = line.episodes().get(index);
                result.add(new PlannedLine(ref.siteKey(), ref.vodId(), line.flag(), EpisodeMatcher.key(episode), confidence, episode));
            }
        }
        result.sort(Comparator.comparingInt(PlannedLine::confidence).reversed()
                .thenComparing(PlannedLine::siteKey)
                .thenComparing(PlannedLine::flag));
        return result;
    }

    public static int medianDuration(List<Long> durations) {
        List<Long> values = new ArrayList<>();
        if (durations != null) for (Long value : durations) if (value != null && value > 0) values.add(value);
        if (values.isEmpty()) return -1;
        values.sort(Long::compareTo);
        int middle = values.size() / 2;
        return (int) Math.min(Integer.MAX_VALUE, values.size() % 2 == 0 ? (values.get(middle - 1) + values.get(middle)) / 2 : values.get(middle));
    }

    public static boolean suspicious(long durationMs, List<Long> peers) {
        return HlsDuration.suspicious(durationMs, medianDuration(peers));
    }
}
