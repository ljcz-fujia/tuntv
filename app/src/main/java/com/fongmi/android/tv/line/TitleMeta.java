package com.fongmi.android.tv.line;

/**
 * Android-free view of the metadata needed to decide whether two results are
 * the same title. Kept separate from {@code Vod} so the rules can be unit
 * tested on a plain JVM.
 */
public record TitleMeta(String name, String year, String cast, String director, String type) {

    public TitleMeta {
        name = nonNull(name);
        year = nonNull(year);
        cast = nonNull(cast);
        director = nonNull(director);
        type = nonNull(type);
    }

    private static String nonNull(String value) {
        return value == null ? "" : value;
    }
}
