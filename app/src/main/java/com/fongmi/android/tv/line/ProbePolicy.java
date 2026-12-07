package com.fongmi.android.tv.line;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * Decides whether a line can be measured at all, before any network call, and
 * why not. Keeping this pure makes the rules auditable.
 */
public final class ProbePolicy {

    public record Classification(int status, String note, boolean probeable) {
    }

    private static final List<String> PAN_PARTS = List.of("quark", "alipan", "aliyundrive", "115.com", "pan.baidu", "baidu.com", "189.cn", "123pan", "uc.cn", "weiyun");

    private ProbePolicy() {
    }

    public static Classification classify(String url, int parse, boolean drm) {
        if (drm) return new Classification(LineStatus.UNSUPPORTED, "DRM", false);
        if (parse == 1) return new Classification(LineStatus.UNSUPPORTED, "需解析", false);
        if (url == null || url.isEmpty()) return new Classification(LineStatus.FAILED, "无地址", false);
        String scheme = scheme(url);
        if (scheme.isEmpty()) return new Classification(LineStatus.FAILED, "无地址", false);
        if (!scheme.equals("http") && !scheme.equals("https")) return new Classification(LineStatus.UNSUPPORTED, "协议 " + scheme, false);
        String host = host(url);
        String lower = host.toLowerCase(Locale.ROOT);
        for (String part : PAN_PARTS) if (lower.contains(part)) return new Classification(LineStatus.SKIP, "网盘", false);
        return new Classification(LineStatus.OK, "", true);
    }

    private static String scheme(String url) {
        try {
            String scheme = URI.create(url).getScheme();
            return scheme == null ? "" : scheme.toLowerCase(Locale.ROOT);
        } catch (RuntimeException e) {
            int colon = url.indexOf(':');
            return colon > 0 ? url.substring(0, colon).toLowerCase(Locale.ROOT) : "";
        }
    }

    private static String host(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? "" : host;
        } catch (RuntimeException e) {
            return "";
        }
    }
}
