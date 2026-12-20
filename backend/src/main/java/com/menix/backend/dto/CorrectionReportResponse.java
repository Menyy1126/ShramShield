package com.menix.backend.dto;

import com.menix.backend.enums.CorrectionStatus;

public record CorrectionReportResponse(String correctionId, String caseId, CorrectionStatus status,
                                       int correctionVersion, int caseVersion) { }
