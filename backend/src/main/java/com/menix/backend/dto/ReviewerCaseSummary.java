package com.menix.backend.dto;

import com.menix.backend.enums.AssistanceStatus;

import java.time.Instant;

public record ReviewerCaseSummary(String caseId, String workerDisplayName, String programId, String periodId,
                                  AssistanceStatus status, int caseVersion, int calculationRevision,
                                  Long estimatedLossPaise, long confirmedSupportPaise, Instant updatedAt) {
}
