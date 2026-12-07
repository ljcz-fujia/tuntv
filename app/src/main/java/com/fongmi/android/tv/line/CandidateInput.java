package com.fongmi.android.tv.line;

import java.util.List;

/**
 * A site result plus the flags discovered by its detail call.
 */
public record CandidateInput(CandidateRef candidate, List<LineRef> lines) {

    public CandidateInput {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
