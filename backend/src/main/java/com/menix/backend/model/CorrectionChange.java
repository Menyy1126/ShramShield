package com.menix.backend.model;

import com.menix.backend.enums.CorrectionChangeType;
import com.menix.backend.enums.PayStatus;

public record CorrectionChange(String shiftId, int expectedEvidenceVersion, CorrectionChangeType changeType,
                               PayStatus proposedPayStatus, Long proposedRetainedPayPaise,
                               Long proposedScheduledPayPaise, Integer oldEvidenceVersion,
                               Integer newEvidenceVersion, PayStatus oldPayStatus, PayStatus newPayStatus) {
    public CorrectionChange {
        if (shiftId == null || shiftId.isBlank() || expectedEvidenceVersion <= 0 || changeType == null) {
            throw new IllegalArgumentException("Correction changes require shift identity and version.");
        }
        if (proposedRetainedPayPaise != null && proposedRetainedPayPaise < 0
                || proposedScheduledPayPaise != null && proposedScheduledPayPaise <= 0) {
            throw new IllegalArgumentException("Proposed pay values are invalid.");
        }
        if (changeType == CorrectionChangeType.PAYMENT_STATUS && proposedPayStatus == null
                || changeType == CorrectionChangeType.WAGE && proposedScheduledPayPaise == null) {
            throw new IllegalArgumentException("Correction proposal does not match its change type.");
        }
    }

    public CorrectionChange verified(Shift oldShift, Shift newShift) {
        return new CorrectionChange(shiftId, expectedEvidenceVersion, changeType, proposedPayStatus,
                proposedRetainedPayPaise, proposedScheduledPayPaise, oldShift.evidenceVersion(),
                newShift.evidenceVersion(), oldShift.attendance().payStatus(), newShift.attendance().payStatus());
    }
}
