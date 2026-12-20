package com.menix.backend.dto;

import com.menix.backend.enums.AssistanceStatus;

public record WorkerCaseSummary(String caseId, String programId, String periodId, AssistanceStatus status,
                                int caseVersion, int calculationRevision, Long estimatedLossPaise,
                                long confirmedSupportPaise, Long remainingGapPaise) {
}
