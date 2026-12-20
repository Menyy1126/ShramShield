package com.menix.backend.dto;

import java.util.List;

public record ShiftListResponse(List<ShiftResponse> items, String nextCursor, int calculationRevision) {
    public ShiftListResponse { items = List.copyOf(items); }
}
