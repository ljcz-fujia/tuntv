package com.fongmi.android.tv.line;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Local set of user-rejected lines. Identity is site + title + flag; the
 * episode is deliberately excluded so a bad line stays rejected for the whole
 * title.
 */
public final class Blocklist {

    private final Set<String> keys = new HashSet<>();

    public Blocklist(Collection<String> keys) {
        if (keys != null) this.keys.addAll(keys);
    }

    public static String key(String siteKey, String vodId, String flag) {
        return siteKey + "|" + vodId + "|" + flag;
    }

    public boolean contains(String siteKey, String vodId, String flag) {
        return keys.contains(key(siteKey, vodId, flag));
    }

    public int size() {
        return keys.size();
    }
}
