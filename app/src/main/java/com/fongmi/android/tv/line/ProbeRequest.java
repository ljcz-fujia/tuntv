package com.fongmi.android.tv.line;

import java.util.Map;

/**
 * One HTTP probe request. The same request object is reused when a playlist
 * points at another playlist or at the first media segment.
 */
public record ProbeRequest(String url, Map<String, String> headers, long sampleBytes, long timeoutMs) {

    public ProbeRequest {
        url = url == null ? "" : url;
        headers = headers == null ? Map.of() : Map.copyOf(headers);
        sampleBytes = Math.max(64L * 1024L, sampleBytes);
        timeoutMs = Math.max(1000L, timeoutMs);
    }

    public ProbeRequest withUrl(String next) {
        return new ProbeRequest(next, headers, sampleBytes, timeoutMs);
    }
}
