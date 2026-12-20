package com.menix.backend.dto;

import com.menix.backend.enums.CorrectionStatus;

import java.util.List;

public record CorrectionComparisonResponse(String correctionId, String caseId, CorrectionStatus status,
                                           Long previousEstimatedLossPaise, Long updatedEstimatedLossPaise,
                                           Long previousRemainingGapPaise, Long updatedRemainingGapPaise,
                                           List<String> changedShifts, long differencePaise,
                                           int calculationRevision, int caseVersion, int correctionVersion,
                                           String explanation) {
    public CorrectionComparisonResponse { changedShifts = List.copyOf(changedShifts); }
}
