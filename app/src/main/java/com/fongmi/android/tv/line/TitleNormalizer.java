package com.fongmi.android.tv.line;

import com.github.catvod.utils.Trans;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Produces a stable comparison key for a title. Keeps season information, drops
 * punctuation, edition suffixes and full-width variants so that "庆余年 第二季",
 * "慶餘年 Season 2" and "庆余年(2024)" with year 2024 land on the same key.
 */
public final class TitleNormalizer {

    private static final Pattern BRACKETS = Pattern.compile("[（(\\[【《][^）)\\]】》]*[）)\\]】》]");
    private static final Pattern SEASON = Pattern.compile("第\\s*([0-9一二三四五六七八九十]+)\\s*季|season\\s*([0-9]{1,2})|\\bs\\s*([0-9]{1,2})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern EDITION = Pattern.compile("高清|超清|蓝光|完整版|未删减|国语|粤语|中字|双语|抢先版|4k|1080p|720p|60帧|hdr|hd", Pattern.CASE_INSENSITIVE);
    private static final Pattern NON_KEY = Pattern.compile("[^\\p{IsHan}a-z0-9]+");
    private static final Pattern YEAR = Pattern.compile("(19\\d{2}|20\\d{2})");
    private static final String CN_NUMBERS = "零一二三四五六七八九十";

    private TitleNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) return "";
        String text = collapseVariants(Trans.t2s(false, raw)).toLowerCase(Locale.ROOT).trim();
        if (text.isEmpty()) return "";
        text = BRACKETS.matcher(text).replaceAll(" ");
        text = EDITION.matcher(text).replaceAll(" ");
        text = normalizeSeason(text);
        text = NON_KEY.matcher(text).replaceAll("");
        return text;
    }

    public static String key(String raw, String year) {
        String normalized = normalize(raw);
        String normalizedYear = normalizeYear(year);
        if (normalizedYear.isEmpty()) normalizedYear = yearOf(raw);
        return normalizedYear.isEmpty() ? normalized : normalized + "|" + normalizedYear;
    }

    public static String normalizeYear(String year) {
        if (year == null) return "";
        Matcher matcher = YEAR.matcher(year);
        return matcher.find() ? matcher.group(1) : "";
    }

    public static String yearOf(String title) {
        if (title == null) return "";
        Matcher matcher = YEAR.matcher(title);
        return matcher.find() ? matcher.group(1) : "";
    }

    private static String collapseVariants(String text) {
        if (text == null || text.isEmpty()) return text;
        return text.replace('馀', '余').replace('祇', '只').replace('牠', '它').replace('喫', '吃');
    }

    private static String normalizeSeason(String text) {
        Matcher matcher = SEASON.matcher(text);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            String value = matcher.group(1) != null ? matcher.group(1) : matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
            matcher.appendReplacement(builder, Matcher.quoteReplacement(" s" + number(value) + " "));
        }
        matcher.appendTail(builder);
        return builder.toString();
    }

    private static int number(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            int index = CN_NUMBERS.indexOf(value);
            return index > 0 ? index : 0;
        }
    }
}
