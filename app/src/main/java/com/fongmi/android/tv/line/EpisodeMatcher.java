package com.fongmi.android.tv.line;

import java.util.List;
import java.util.Locale;

/**
 * Maps the episode the user wants onto a line's episode list. Mirrors the
 * scoring already used by FongMi's own episode finder: exact name, then number,
 * then containment.
 */
public final class EpisodeMatcher {

    private EpisodeMatcher() {
    }

    public static int find(List<EpisodeRef> episodes, String wantedName, int wantedNumber) {
        if (episodes == null || episodes.isEmpty()) return -1;
        String wanted = clean(wantedName);
        if (!wanted.isEmpty()) {
            for (int i = 0; i < episodes.size(); i++) {
                if (clean(episodes.get(i).name()).equals(wanted)) return i;
            }
        }
        if (wantedNumber >= 0) {
            for (int i = 0; i < episodes.size(); i++) {
                if (episodes.get(i).number() == wantedNumber) return i;
            }
        }
        if (!wanted.isEmpty() && wanted.length() >= 2) {
            for (int i = 0; i < episodes.size(); i++) {
                String name = clean(episodes.get(i).name());
                if (name.length() >= 2 && name.contains(wanted)) return i;
            }
            for (int i = 0; i < episodes.size(); i++) {
                String name = clean(episodes.get(i).name());
                if (name.length() >= 2 && wanted.contains(name)) return i;
            }
        }
        return episodes.size() == 1 && wanted.isEmpty() && wantedNumber < 0 ? 0 : -1;
    }

    public static String key(EpisodeRef episode) {
        if (episode == null) return "movie";
        String name = clean(episode.name());
        if (!name.isEmpty()) return name;
        return episode.number() >= 0 ? String.valueOf(episode.number()) : "movie";
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
