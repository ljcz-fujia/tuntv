package com.fongmi.android.tv.line;

import java.util.List;

/**
 * Storage seam for probe results. The Room implementation lives next to the DAO;
 * tests can use an in-memory one.
 */
public interface ProbeCache {

    LineProbe find(String siteKey, String vodId, String flag, String episodeKey);

    void save(LineProbe item);

    List<LineProbe> findByTitle(String titleKey, String episodeKey);

    void deleteOlderThan(long before);

    void deleteAll();
}
