package com.menix.backend.model;

import com.menix.backend.enums.EvidenceStatus;

import java.time.Instant;
import java.util.Set;

/** Immutable, reviewed version of a construction order. */
public record RestrictionRevision(
        String orderId,
        int revision,
        String authority,
        String sourceRef,
        Instant publishedAt,
        TimeInterval effectiveInterval,
        String zoneId,
        String districtId,
        Set<String> activityCodes,
        Set<String> siteCategories,
        EvidenceStatus verificationStatus,
        boolean revoked
) {
    public RestrictionRevision {
        require(orderId, "orderId");
        require(authority, "authority");
        require(sourceRef, "sourceRef");
        require(zoneId, "zoneId");
        if (revision <= 0 || publishedAt == null || verificationStatus == null) {
            throw new IllegalArgumentException("A restriction revision requires version, publication time and status.");
        }
        activityCodes = Set.copyOf(activityCodes);
        siteCategories = Set.copyOf(siteCategories);
        if (activityCodes.isEmpty() || siteCategories.isEmpty()) {
            throw new IllegalArgumentException("A restriction must identify activities and site categories.");
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required.");
    }
}
