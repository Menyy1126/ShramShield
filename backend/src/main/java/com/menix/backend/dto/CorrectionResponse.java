package com.menix.backend.dto;

import com.menix.backend.enums.CorrectionStatus;
import com.menix.backend.enums.PayStatus;

import java.util.List;

public record CorrectionResponse(String correctionId, String caseId, CorrectionStatus status,
                                 int correctionVersion, int beforeRevision, Integer afterRevision,
                                 String reason, List<Change> changes, String reviewReason, int caseVersion) {
    public record Change(String shiftId, Integer oldEvidenceVersion, Integer newEvidenceVersion,
                         PayStatus oldPayStatus, PayStatus newPayStatus, PayStatus proposedPayStatus,
                         Long proposedRetainedPayPaise, Long proposedScheduledPayPaise) { }
}
