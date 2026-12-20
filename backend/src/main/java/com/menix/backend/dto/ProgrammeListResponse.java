package com.menix.backend.dto;

import java.time.Instant;
import java.util.List;

public record ProgrammeListResponse(List<Item> items, String nextCursor) {
    public ProgrammeListResponse { items = List.copyOf(items); }
    public record Item(String programId, String programLabel, String periodId, String periodLabel,
                       Instant coverageStart, Instant coverageEnd, Instant opensAt, Instant closesAt,
                       boolean active, String currency) { }
}
