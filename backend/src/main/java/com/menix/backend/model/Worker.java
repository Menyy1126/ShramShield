package com.menix.backend.model;

import java.util.Set;

public record Worker(
        String workerId,
        String displayName,
        String occupation,
        Set<String> skillCodes,
        String siteId,
        long dailyWagePaise,
        String preferredLanguage,
        int profileVersion
) {
    public Worker {
        requireText(workerId, "workerId");
        requireText(displayName, "displayName");
        requireText(occupation, "occupation");
        requireText(siteId, "siteId");
        if (dailyWagePaise <= 0) {
            throw new IllegalArgumentException("dailyWagePaise must be positive.");
        }
        if (!Set.of("en", "hi").contains(preferredLanguage)) {
            throw new IllegalArgumentException("preferredLanguage must be en or hi.");
        }
        if (profileVersion <= 0) {
            throw new IllegalArgumentException("profileVersion must be positive.");
        }
        skillCodes = Set.copyOf(skillCodes);
    }

    public Worker withPreferences(Set<String> skills, String language) {
        return new Worker(workerId, displayName, occupation, skills, siteId, dailyWagePaise, language,
                Math.addExact(profileVersion, 1));
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required.");
        }
    }
}
