package com.menix.backend.model;

import java.time.Instant;
import java.util.List;

public record ImpactAssessment(
        String workerId,
        String programId,
        String periodId,
        String caseId,
        int calculationRevision,
        int restrictionAffectedShifts,
        int verifiedUnpaidShifts,
        int pendingShifts,
        Long estimatedLossPaise,
        long confirmedSupportPaise,
        Long remainingGapPaise,
        String currency,
        boolean canRequestAssistance,
        Instant snapshotAt,
        List<IncomeLossBreakdown> breakdowns
) {
    public ImpactAssessment {
        if (workerId == null || workerId.isBlank() || calculationRevision <= 0
                || restrictionAffectedShifts < 0 || verifiedUnpaidShifts < 0
                || verifiedUnpaidShifts > restrictionAffectedShifts
                || pendingShifts < 0 || confirmedSupportPaise < 0 || snapshotAt == null) {
            throw new IllegalArgumentException("Impact assessment values are invalid.");
        }
        if (estimatedLossPaise != null && estimatedLossPaise < 0
                || remainingGapPaise != null && remainingGapPaise < 0) {
            throw new IllegalArgumentException("Impact totals cannot be negative.");
        }
        breakdowns = List.copyOf(breakdowns);
    }

    public int affectedShifts() {
        return restrictionAffectedShifts;
    }
}
