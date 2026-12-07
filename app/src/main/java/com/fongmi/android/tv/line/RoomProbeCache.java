package com.fongmi.android.tv.line;

import com.fongmi.android.tv.db.AppDatabase;

import java.util.List;

/**
 * Room-backed probe cache. Keeps the platform dependency at the edge; the TTL
 * rules live in {@link CachedProbeStore}.
 */
public final class RoomProbeCache implements ProbeCache {

    @Override
    public LineProbe find(String siteKey, String vodId, String flag, String episodeKey) {
        return AppDatabase.get().getLineProbeDao().find(siteKey, vodId, flag, episodeKey);
    }

    @Override
    public void save(LineProbe item) {
        AppDatabase.get().getLineProbeDao().save(item);
    }

    @Override
    public List<LineProbe> findByTitle(String titleKey, String episodeKey) {
        return AppDatabase.get().getLineProbeDao().findByTitle(titleKey, episodeKey);
    }

    @Override
    public void deleteOlderThan(long before) {
        AppDatabase.get().getLineProbeDao().deleteOlderThan(before);
    }

    @Override
    public void deleteAll() {
        AppDatabase.get().getLineProbeDao().deleteAll();
    }
}
