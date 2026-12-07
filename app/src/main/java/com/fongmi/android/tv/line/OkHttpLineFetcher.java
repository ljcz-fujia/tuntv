package com.fongmi.android.tv.line;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Limited HTTP read used by the probe. Measured from the call start so TTFB and
 * total time are directly comparable. Never reads more than sampleBytes.
 */
public final class OkHttpLineFetcher implements LineFetcher {

    private static final int TEXT_PREFIX_LIMIT = 64 * 1024;
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build();

    @Override
    public FetchResult fetch(ProbeRequest probe) {
        long start = System.nanoTime();
        long ttfb = 0;
        Response response = null;
        try {
            Request.Builder builder = new Request.Builder().url(probe.url());
            boolean hasUserAgent = false;
            for (Map.Entry<String, String> header : probe.headers().entrySet()) {
                if ("user-agent".equalsIgnoreCase(header.getKey())) hasUserAgent = true;
                builder.header(header.getKey(), header.getValue());
            }
            if (!hasUserAgent) builder.header("User-Agent", "Mozilla/5.0 (Linux; Android 12; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
            builder.header("Accept-Encoding", "identity");
            builder.header("Range", "bytes=0-" + (probe.sampleBytes() - 1));
            okhttp3.Call call = CLIENT.newCall(builder.build());
            call.timeout().timeout(probe.timeoutMs(), TimeUnit.MILLISECONDS);
            response = call.execute();
            ttfb = elapsedMs(start);
            int code = response.code();
            ResponseBody body = response.body();
            if (body == null) return FetchResult.failed(ttfb, elapsedMs(start), code, "空响应");
            String contentType = body.contentType() == null ? "" : body.contentType().toString();
            String finalUrl = response.request().url().toString();
            boolean text = isText(contentType, finalUrl);
            StringBuilder prefix = text ? new StringBuilder() : null;
            int bytes = 0;
            byte[] buffer = new byte[16 * 1024];
            try (InputStream input = body.byteStream()) {
                int read;
                while (bytes < probe.sampleBytes() && (read = input.read(buffer, 0, (int) Math.min(buffer.length, probe.sampleBytes() - bytes))) > 0) {
                    bytes += read;
                    if (prefix != null && prefix.length() < TEXT_PREFIX_LIMIT) prefix.append(new String(buffer, 0, read, java.nio.charset.StandardCharsets.UTF_8));
                }
            }
            return new FetchResult(code, ttfb, elapsedMs(start), bytes, prefix == null ? "" : prefix.toString(), finalUrl, contentType, null);
        } catch (IOException e) {
            return FetchResult.failed(ttfb, elapsedMs(start), response == null ? 0 : response.code(), e.getMessage() == null ? "IO" : e.getMessage());
        } finally {
            if (response != null) response.close();
        }
    }

    private static boolean isText(String contentType, String url) {
        String type = contentType == null ? "" : contentType.toLowerCase();
        String path = url == null ? "" : url.toLowerCase();
        return type.contains("text") || type.contains("mpegurl") || path.contains(".m3u8") || path.endsWith(".mpd");
    }

    private static long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }
}
