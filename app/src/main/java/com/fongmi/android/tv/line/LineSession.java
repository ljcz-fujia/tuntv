package com.fongmi.android.tv.line;

import com.fongmi.android.tv.api.SiteApi;
import com.fongmi.android.tv.bean.Flag;
import com.fongmi.android.tv.bean.Result;
import com.fongmi.android.tv.bean.Vod;
import com.fongmi.android.tv.setting.LineSpeedSetting;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * One search session: expand details, plan candidates, probe them and stream a
 * {@link LineBoard} to the listener. All listener callbacks happen on worker
 * threads; the UI must post them to the main thread.
 */
public final class LineSession {

    public interface Listener {
        void onBoard(LineBoard board);

        void onDone(LineBoard board);
    }

    private static final int MAX_DETAILS = 16;
    private static final int MAX_PROBES = 12;

    private final ExecutorService detailPool = Executors.newFixedThreadPool(6);
    private final ExecutorService probePool = Executors.newFixedThreadPool(6);
    private final LineBoard board = new LineBoard();
    private volatile Listener listener;
    private volatile boolean cancelled;

    public void start(Vod seed, List<Vod> results, String episodeName, int episodeNumber, Listener listener) {
        this.listener = listener;
        this.cancelled = false;
        if (seed == null || results == null || results.isEmpty()) {
            listener.onDone(board);
            return;
        }
        TitleMeta seedMeta = LineMappers.meta(seed);
        String titleKey = TitleNormalizer.key(seed.getName(), seed.getYear());
        List<Vod> items = results.size() > MAX_DETAILS ? new ArrayList<>(results.subList(0, MAX_DETAILS)) : new ArrayList<>(results);
        List<CompletableFuture<CandidateInput>> details = new ArrayList<>();
        for (Vod item : items) details.add(CompletableFuture.supplyAsync(() -> CandidateLoader.load(item), detailPool));
        CompletableFuture.allOf(details.toArray(new CompletableFuture[0])).whenComplete((ignored, error) -> {
            if (cancelled) return;
            List<CandidateInput> inputs = new ArrayList<>();
            for (CompletableFuture<CandidateInput> future : details) {
                try {
                    CandidateInput input = future.join();
                    if (input != null) inputs.add(input);
                } catch (RuntimeException ignoredError) {
                }
            }
            List<PlannedLine> planned = CandidatePlanner.plan(seedMeta, episodeName, episodeNumber, inputs);
            Blocklist blocklist = LineBlockStore.load();
            List<PlannedLine> usable = new ArrayList<>();
            for (PlannedLine line : planned) {
                if (usable.size() >= MAX_PROBES) break;
                if (!blocklist.contains(line.siteKey(), line.vodId(), line.flag())) usable.add(line);
            }
            if (usable.isEmpty()) {
                listener.onDone(board);
                return;
            }
            long sample = LineSpeedSetting.getQuickSample();
            List<CompletableFuture<Void>> probes = new ArrayList<>();
            for (PlannedLine line : usable) probes.add(CompletableFuture.runAsync(() -> probe(line, titleKey, sample, blocklist), probePool));
            CompletableFuture.allOf(probes.toArray(new CompletableFuture[0])).whenComplete((done, failure) -> listener.onDone(board));
        });
    }


    /**
     * Probe only the flags already present in a detail result. Used by the
     * detail page before cross-site aggregation is available.
     */
    public void startDetail(Vod vod, String titleKey, Listener listener) {
        this.listener = listener;
        this.cancelled = false;
        List<PlannedLine> lines = new ArrayList<>();
        for (Flag flag : vod.getFlags()) {
            List<EpisodeRef> episodes = LineMappers.episodes(flag);
            if (episodes.isEmpty()) continue;
            EpisodeRef episode = episodes.get(0);
            lines.add(new PlannedLine(vod.getSiteKey(), vod.getId(), flag.getFlag(), EpisodeMatcher.key(episode), 100, episode));
        }
        if (lines.isEmpty()) {
            listener.onDone(board);
            return;
        }
        Blocklist blocklist = LineBlockStore.load();
        long sample = LineSpeedSetting.getQuickSample();
        List<CompletableFuture<Void>> probes = new ArrayList<>();
        for (PlannedLine line : lines) probes.add(CompletableFuture.runAsync(() -> probe(line, titleKey, sample, blocklist), probePool));
        CompletableFuture.allOf(probes.toArray(new CompletableFuture[0])).whenComplete((done, failure) -> {
            Listener current = listener;
            if (current != null) current.onDone(board);
        });
    }

    public void cancel() {
        cancelled = true;
        detailPool.shutdownNow();
        probePool.shutdownNow();
    }

    private void probe(PlannedLine line, String titleKey, long sampleBytes, Blocklist blocklist) {
        if (cancelled) return;
        try {
            Result result = SiteApi.playerContent(line.siteKey(), line.flag(), line.episode().url());
            int parse = result.getParse() == null ? 0 : result.getParse();
            boolean drm = result.getDrm() != null;
            LineProbe probe = LineProbeRepository.get().probe(line, titleKey, result.getRealUrl(), result.getHeader(), parse, drm, sampleBytes);
            publish(line, probe, blocklist);
        } catch (Exception e) {
            LineProbe probe = new LineProbe(line.siteKey(), line.vodId(), line.flag(), line.episodeKey());
            probe.titleKey = titleKey;
            probe.confidence = line.confidence();
            probe.status = LineStatus.FAILED;
            probe.note = e.getMessage() == null ? "解析失败" : e.getMessage();
            probe.testedAt = System.currentTimeMillis();
            publish(line, probe, blocklist);
        }
    }

    private void publish(PlannedLine line, LineProbe probe, Blocklist blocklist) {
        LineBoard.Entry entry = new LineBoard.Entry(
                line.key(),
                line.siteKey(),
                line.flag(),
                line.episodeKey(),
                line.confidence(),
                probe.status,
                true,
                blocklist.contains(line.siteKey(), line.vodId(), line.flag()),
                probe.rate(),
                probe.ttfbMs,
                probe.testedAt,
                probe.note);
        synchronized (board) {
            board.upsert(entry);
        }
        Listener current = listener;
        if (current != null) current.onBoard(board);
    }

    public LineBoard board() {
        return board;
    }
}
