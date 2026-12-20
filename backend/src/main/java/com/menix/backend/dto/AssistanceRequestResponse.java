package com.menix.backend.dto;

import com.menix.backend.enums.AssistanceStatus;

public record AssistanceRequestResponse(String resolution, String caseId, AssistanceStatus status,
                                        int caseVersion, int calculationRevision, Long estimatedLossPaise,
                                        long confirmedSupportPaise, Long remainingGapPaise, String currency) { }
