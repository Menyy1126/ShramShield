package com.menix.backend.dto;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public record RestrictionListResponse(String siteId, String periodId, List<Item> items) {
    public RestrictionListResponse { items = List.copyOf(items); }
    public record Item(String orderId, int revision, String authority, String sourceRef, Instant publishedAt,
                       Instant effectiveFrom, Instant effectiveTo, String zoneId, Set<String> activityCodes,
                       Set<String> siteCategories, List<String> exemptions, String verificationStatus) {
        public Item { activityCodes = Set.copyOf(activityCodes); siteCategories = Set.copyOf(siteCategories); exemptions = List.copyOf(exemptions); }
    }
}
