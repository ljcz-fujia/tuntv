package com.fongmi.android.tv.line;

import com.fongmi.android.tv.api.SiteApi;
import com.fongmi.android.tv.bean.Result;
import com.fongmi.android.tv.bean.Vod;

/**
 * Expands one search result into the flags and episodes the planner needs.
 */
public final class CandidateLoader {

    private CandidateLoader() {
    }

    public static CandidateInput load(Vod item) {
        if (item == null || item.getSite() == null) return null;
        try {
            Result detail = SiteApi.detailContent(item.getSiteKey(), item.getId());
            Vod full = detail.getList().isEmpty() ? item : detail.getList().get(0);
            full.setSite(item.getSite());
            return new CandidateInput(new CandidateRef(item.getSiteKey(), item.getId(), LineMappers.meta(full)), LineMappers.lines(full.getFlags()));
        } catch (Exception e) {
            return null;
        }
    }
}
