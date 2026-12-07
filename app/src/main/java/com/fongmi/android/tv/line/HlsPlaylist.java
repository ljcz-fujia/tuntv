package com.fongmi.android.tv.line;

import java.net.URI;

/**
 * Minimal HLS playlist navigation: the first non-comment line is either a
 * variant playlist (master) or the first segment (media). Nested playlists are
 * handled by the caller with a depth limit.
 */
public final class HlsPlaylist {

    private HlsPlaylist() {
    }

    public static boolean isHls(String url, String contentType, String text) {
        if (text != null && text.startsWith("#EXTM3U")) return true;
        if (contentType != null && contentType.toLowerCase().contains("mpegurl")) return true;
        return url != null && url.toLowerCase().contains(".m3u8");
    }

    public static String firstPlayable(String manifest, String baseUrl) {
        if (manifest == null || manifest.isEmpty()) return null;
        for (String raw : manifest.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            return resolve(baseUrl, line);
        }
        return null;
    }

    public static String resolve(String baseUrl, String reference) {
        if (reference == null || reference.isEmpty()) return null;
        try {
            if (reference.startsWith("http://") || reference.startsWith("https://")) return reference;
            URI base = URI.create(baseUrl == null ? "" : baseUrl);
            URI resolved = base.resolve(reference);
            return resolved == null ? null : resolved.toString();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
