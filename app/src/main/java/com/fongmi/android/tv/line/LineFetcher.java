package com.fongmi.android.tv.line;

/**
 * Seam over the HTTP stack so the probe rules can be tested without a server.
 */
public interface LineFetcher {

    FetchResult fetch(ProbeRequest request);
}
