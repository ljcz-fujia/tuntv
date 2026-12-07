package com.fongmi.android.tv.line;

/**
 * Sums #EXTINF durations from a media playlist. Master playlists return -1
 * because they carry no duration. Used only as a sanity check: a line whose
 * total runtime is far below its peers is probably a trailer or a clip.
 */
public final class HlsDuration {

    private HlsDuration() {
    }

    public static long parseMillis(String manifest) {
        if (manifest == null || manifest.isEmpty()) return -1;
        if (!manifest.startsWith("#EXTM3U") && !manifest.contains("#EXTINF:")) return -1;
        double totalSeconds = 0;
        boolean found = false;
        for (String line : manifest.split("\\r?\\n")) {
            String text = line.trim();
            if (!text.startsWith("#EXTINF:")) continue;
            int comma = text.indexOf(',');
            String value = comma > 0 ? text.substring(8, comma).trim() : text.substring(8).trim();
            try {
                totalSeconds += Double.parseDouble(value);
                found = true;
            } catch (NumberFormatException ignored) {
            }
        }
        return found ? Math.round(totalSeconds * 1000d) : -1;
    }

    public static boolean suspicious(long durationMs, long medianMs) {
        return durationMs > 0 && medianMs > 0 && durationMs < medianMs / 2;
    }
}
