package com.fongmi.android.tv.line;

import java.util.List;

/**
 * One flag (line) with its episode list, reduced to matching data.
 */
public record LineRef(String flag, List<EpisodeRef> episodes) {

    public LineRef {
        flag = flag == null ? "" : flag;
        episodes = episodes == null ? List.of() : List.copyOf(episodes);
    }
}
