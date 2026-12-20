package com.menix.backend.model;

import java.time.Instant;
import java.util.List;

/** Immutable financial snapshot attached to a case; old revisions are retained after correction. */
public record CalculationRevision(String caseId, int revision, int restrictionAffectedShifts,
                                  int verifiedUnpaidShifts, int pendingShifts,
                                  Long estimatedLossPaise, long confirmedSupportPaise, Long remainingGapPaise,
                                  Instant calculatedAt, String explanation, List<IncomeLossBreakdown> breakdowns) {
    public CalculationRevision {
        if (caseId == null || caseId.isBlank() || revision <= 0 || restrictionAffectedShifts < 0
                || verifiedUnpaidShifts < 0 || verifiedUnpaidShifts > restrictionAffectedShifts || pendingShifts < 0
                || confirmedSupportPaise < 0 || calculatedAt == null || explanation == null) {
            throw new IllegalArgumentException("Calculation revision identity, totals and timestamp are required.");
        }
        if (estimatedLossPaise != null && estimatedLossPaise < 0 || remainingGapPaise != null && remainingGapPaise < 0) {
            throw new IllegalArgumentException("Calculation revision totals cannot be negative.");
        }
        breakdowns = List.copyOf(breakdowns);
    }
}
