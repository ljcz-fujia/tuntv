package com.fongmi.android.tv.line;

import com.fongmi.android.tv.bean.Episode;
import com.fongmi.android.tv.bean.Flag;
import com.fongmi.android.tv.bean.Vod;

import java.util.ArrayList;
import java.util.List;

/**
 * Bridges Android beans to the pure matching rules.
 */
public final class LineMappers {

    private LineMappers() {
    }

    public static TitleMeta meta(Vod vod) {
        if (vod == null) return new TitleMeta("", "", "", "", "");
        return new TitleMeta(vod.getName(), vod.getYear(), vod.getActor(), vod.getDirector(), vod.getTypeName());
    }

    public static List<EpisodeRef> episodes(Flag flag) {
        List<EpisodeRef> result = new ArrayList<>();
        if (flag == null) return result;
        for (Episode episode : flag.getEpisodes()) result.add(new EpisodeRef(episode.getName(), episode.getNumber(), episode.getUrl()));
        return result;
    }

    public static List<LineRef> lines(List<Flag> flags) {
        List<LineRef> result = new ArrayList<>();
        if (flags == null) return result;
        for (Flag flag : flags) result.add(new LineRef(flag.getFlag(), episodes(flag)));
        return result;
    }
}
