package com.fongmi.android.tv.line;

/**
 * Probe outcome codes shared by the Room entity and the pure ranking rules.
 */
public final class LineStatus {

    public static final int OK = 0;
    public static final int FAILED = 1;
    public static final int UNSUPPORTED = 2;
    public static final int SKIP = 3;

    private LineStatus() {
    }
}
