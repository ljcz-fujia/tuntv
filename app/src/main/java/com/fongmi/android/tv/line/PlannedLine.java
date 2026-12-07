package com.fongmi.android.tv.line;

/**
 * A line that survived title and episode matching, ready to be probed.
 */
public record PlannedLine(String siteKey, String vodId, String flag, String episodeKey, int confidence, EpisodeRef episode) {

    public String key() {
        return siteKey + "|" + vodId + "|" + flag;
    }
}
