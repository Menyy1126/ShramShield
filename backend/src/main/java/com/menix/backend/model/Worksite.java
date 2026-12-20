package com.menix.backend.model;

import java.util.List;
import java.util.Set;

public record Worksite(
        String siteId,
        String zoneId,
        String districtId,
        String category,
        Set<String> activityCodes,
        String contractorId,
        List<WorksiteExemption> exemptions,
        int siteVersion
) {
    public Worksite {
        if (siteId == null || siteId.isBlank() || zoneId == null || zoneId.isBlank()
                || category == null || category.isBlank() || siteVersion <= 0
                || activityCodes == null || exemptions == null) {
            throw new IllegalArgumentException("Worksite identity, zone, category and positive version are required.");
        }
        activityCodes = Set.copyOf(activityCodes);
        exemptions = List.copyOf(exemptions);
    }

    public WorksiteExemption exemptionFor(String orderId, int revision) {
        return exemptions.stream()
                .filter(exemption -> exemption.orderId().equals(orderId) && exemption.revision() == revision)
                .findFirst()
                .orElse(null);
    }
}
