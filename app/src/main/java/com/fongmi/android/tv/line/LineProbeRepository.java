package com.fongmi.android.tv.line;

import com.fongmi.android.tv.setting.LineSpeedSetting;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single entry point for probing a planned line and updating both the Room
 * cache and the EWMA used by the ranker.
 */
public final class LineProbeRepository {

    private static final long TIMEOUT_MS = 12000L;

    private final LineProber prober;
    private final CachedProbeStore store;
    private final ExecutorService writer = Executors.newSingleThreadExecutor();

    private static final class Loader {
        static final LineProbeRepository INSTANCE = new LineProbeRepository();
    }

    public static LineProbeRepository get() {
        return Loader.INSTANCE;
    }

    private LineProbeRepository() {
        this.prober = new LineProber(new OkHttpLineFetcher());
        this.store = new CachedProbeStore(new RoomProbeCache());
    }

    public LineProbe probe(PlannedLine line, String titleKey, String url, Map<String, String> headers, int parse, boolean drm, long sampleBytes) {
        LineProbe previous = store.getAny(line.siteKey(), line.vodId(), line.flag(), line.episodeKey());
        ProbeOutcome outcome = prober.probe(new ProbeRequest(url, headers, sampleBytes, TIMEOUT_MS), parse, drm);
        LineProbe probe = new LineProbe(line.siteKey(), line.vodId(), line.flag(), line.episodeKey());
        probe.titleKey = titleKey == null ? "" : titleKey;
        probe.confidence = line.confidence();
        probe.status = outcome.status();
        probe.ttfbMs = outcome.ttfbMs();
        probe.bytesPerSec = outcome.bytesPerSec();
        probe.sampleBytes = outcome.sampleBytes();
        probe.note = outcome.note();
        probe.testedAt = System.currentTimeMillis();
        long previousRate = previous == null ? 0 : previous.ewmaBytesPerSec;
        probe.ewmaBytesPerSec = Ewma.update(previousRate, outcome.bytesPerSec(), Ewma.DEFAULT_WEIGHT);
        store.save(probe);
        return probe;
    }

    public LineProbe cached(PlannedLine line) {
        return store.getFresh(line.siteKey(), line.vodId(), line.flag(), line.episodeKey(), LineSpeedSetting.getSuccessTtl(), LineSpeedSetting.getFailureTtl());
    }

    public List<LineProbe> byTitle(String titleKey, String episodeKey) {
        return store.byTitle(titleKey, episodeKey);
    }

    public void prune() {
        store.prune(LineSpeedSetting.getSuccessTtl(), LineSpeedSetting.getFailureTtl());
    }

    public void clear() {
        store.clear();
    }

    /**
     * Records a real playback sample. This is the primary ranking source: a
     * line is only "fast" because it actually played fast.
     */
    public void recordPlayback(String siteKey, String vodId, String flag, long bytesPerSec) {
        if (bytesPerSec <= 0) return;
        writer.execute(() -> {
            LineProbe previous = store.getAny(siteKey, vodId, flag, "");
            LineProbe probe = new LineProbe(siteKey, vodId, flag, "");
            probe.confidence = 100;
            probe.status = LineStatus.OK;
            probe.bytesPerSec = bytesPerSec;
            probe.testedAt = System.currentTimeMillis();
            long previousRate = previous == null ? 0 : previous.ewmaBytesPerSec;
            probe.ewmaBytesPerSec = Ewma.update(previousRate, bytesPerSec, 0.5d);
            store.save(probe);
        });
    }

    public LineProbe line(String siteKey, String vodId, String flag) {
        return store.getAny(siteKey, vodId, flag, "");
    }

    public void recordPlaybackFailure(String siteKey, String vodId, String flag, String note) {
        writer.execute(() -> {
            LineProbe previous = store.getAny(siteKey, vodId, flag, "");
            LineProbe probe = new LineProbe(siteKey, vodId, flag, "");
            probe.confidence = 100;
            probe.status = LineStatus.FAILED;
            probe.note = note == null ? "" : note;
            probe.testedAt = System.currentTimeMillis();
            probe.ewmaBytesPerSec = previous == null ? 0 : previous.ewmaBytesPerSec;
            store.save(probe);
        });
    }
}
