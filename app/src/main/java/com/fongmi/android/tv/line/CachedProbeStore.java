package com.fongmi.android.tv.line;

import java.util.List;
import java.util.function.LongSupplier;

/**
 * Applies TTL rules on top of a {@link ProbeCache}. Successes live longer than
 * failures, and a cached hit never touches the network.
 */
public final class CachedProbeStore {

    private final ProbeCache cache;
    private final LongSupplier clock;

    public CachedProbeStore(ProbeCache cache) {
        this(cache, System::currentTimeMillis);
    }

    public CachedProbeStore(ProbeCache cache, LongSupplier clock) {
        this.cache = cache;
        this.clock = clock;
    }

    public LineProbe getFresh(String siteKey, String vodId, String flag, String episodeKey, long successTtl, long failureTtl) {
        LineProbe probe = cache.find(siteKey, vodId, flag, episodeKey);
        return probe != null && probe.isFresh(clock.getAsLong(), successTtl, failureTtl) ? probe : null;
    }

    public LineProbe getAny(String siteKey, String vodId, String flag, String episodeKey) {
        return cache.find(siteKey, vodId, flag, episodeKey);
    }

    public void save(LineProbe probe) {
        if (probe != null) cache.save(probe);
    }

    public List<LineProbe> byTitle(String titleKey, String episodeKey) {
        return cache.findByTitle(titleKey, episodeKey);
    }

    public void prune(long successTtl, long failureTtl) {
        cache.deleteOlderThan(clock.getAsLong() - Math.max(successTtl, failureTtl));
    }

    public void clear() {
        cache.deleteAll();
    }
}
