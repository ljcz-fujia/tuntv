package com.fongmi.android.tv.line;

/**
 * Runs the probe protocol: policy check, then fetch the URL, follow up to three
 * playlist levels, and measure the first real media read. No Android types.
 */
public final class LineProber {

    private static final int MAX_PLAYLIST_DEPTH = 3;

    private final LineFetcher fetcher;

    public LineProber(LineFetcher fetcher) {
        this.fetcher = fetcher;
    }

    public ProbeOutcome probe(ProbeRequest request, int parse, boolean drm) {
        ProbePolicy.Classification classification = ProbePolicy.classify(request.url(), parse, drm);
        if (!classification.probeable()) return ProbeOutcome.of(classification.status(), classification.note());
        long start = System.nanoTime();
        FetchResult current = fetcher.fetch(request);
        if (!current.ok()) return failure(current);
        String text = current.text();
        long hlsDuration = -1;
        for (int depth = 0; depth < MAX_PLAYLIST_DEPTH && HlsPlaylist.isHls(current.finalUrl(), current.contentType(), text); depth++) {
            long duration = HlsDuration.parseMillis(text);
            if (duration > 0) hlsDuration = duration;
            String next = HlsPlaylist.firstPlayable(text, current.finalUrl());
            if (next == null) return ProbeOutcome.failed("空清单");
            current = fetcher.fetch(request.withUrl(next));
            if (!current.ok()) return failure(current);
            text = current.text();
        }
        if (HlsPlaylist.isHls(current.finalUrl(), current.contentType(), text)) return ProbeOutcome.failed("清单层级过深");
        if (current.bytes() <= 0) return ProbeOutcome.failed("无数据");
        long throughputMs = Math.max(1, current.elapsedMs() - current.ttfbMs());
        long bytesPerSecond = current.bytes() * 1000L / throughputMs;
        long durationMs = (System.nanoTime() - start) / 1_000_000L;
        return new ProbeOutcome(LineStatus.OK, (int) Math.min(Integer.MAX_VALUE, current.ttfbMs()), bytesPerSecond, current.bytes(), "", durationMs, hlsDuration);
    }

    private ProbeOutcome failure(FetchResult result) {
        if (result.error() != null && !result.error().isEmpty()) return ProbeOutcome.failed(result.error());
        return ProbeOutcome.failed("HTTP " + result.code());
    }
}
