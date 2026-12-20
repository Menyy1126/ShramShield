package com.menix.backend.dto;

import java.time.Instant;

public record ImpactResponse(String workerId, String programId, String periodId, String caseId,
                             int calculationRevision, int restrictionAffectedShifts, int affectedShifts, int verifiedUnpaidShifts, int pendingShifts,
                             Long estimatedLossPaise, long confirmedSupportPaise, Long remainingGapPaise,
                             String currency, boolean canRequestAssistance, Instant snapshotAt) { }
