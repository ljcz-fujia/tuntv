package com.fongmi.android.tv.line;

/**
 * A line's episode list entry: display name, numeric hint and the URL/id the
 * spider needs to resolve it.
 */
public record EpisodeRef(String name, int number, String url) {

    public EpisodeRef {
        name = name == null ? "" : name;
        url = url == null ? "" : url;
    }

    public EpisodeRef(String name, int number) {
        this(name, number, "");
    }
}
