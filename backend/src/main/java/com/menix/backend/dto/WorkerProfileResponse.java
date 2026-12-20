package com.menix.backend.dto;

import java.util.Set;

public record WorkerProfileResponse(String workerId, String displayName, String occupation,
                                    Set<String> skillCodes, SiteSummary site, long dailyWagePaise,
                                    String preferredLanguage, int profileVersion) {
    public record SiteSummary(String siteId, String label) { }
}
