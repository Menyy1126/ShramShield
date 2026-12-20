package com.menix.backend.model;

import com.menix.backend.enums.AssistanceStatus;

import java.util.List;
import java.time.Instant;

public record AssistanceCase(String caseId, String workerId, String programId, String periodId,
                             AssistanceStatus status, int caseVersion, int calculationRevision,
                             Long estimatedLossPaise, long confirmedSupportPaise, Long remainingGapPaise,
                             List<AssistanceReceipt> receipts, String pendingCorrectionId,
                             String siteId, String orgId, String reviewerId, Instant updatedAt) {
    public AssistanceCase(String id, String worker, String program, String period, AssistanceStatus status,
                          int version, int revision, Long loss, long support, Long gap,
                          List<AssistanceReceipt> receipts, String pending) {
        this(id, worker, program, period, status, version, revision, loss, support, gap, receipts,
                pending, "A", "O1", "R01", Instant.now());
    }

    public AssistanceCase advance(AssistanceStatus next, AssistanceReceipt receipt) {
        var ledger = new java.util.ArrayList<>(receipts);
        long support = confirmedSupportPaise;
        if (receipt != null) {
            ledger.add(receipt);
            support = Math.addExact(support, receipt.amountPaise());
        }
        return new AssistanceCase(caseId, workerId, programId, periodId, next, Math.incrementExact(caseVersion),
                calculationRevision, estimatedLossPaise, support, Math.max(0, estimatedLossPaise - support),
                ledger, pendingCorrectionId, siteId, orgId, reviewerId, Instant.now());
    }
    public AssistanceCase {
        if (caseId == null || caseId.isBlank() || workerId == null || workerId.isBlank()
                || programId == null || programId.isBlank() || periodId == null || periodId.isBlank()
                || status == null || caseVersion <= 0 || calculationRevision <= 0 || confirmedSupportPaise < 0) {
            throw new IllegalArgumentException("Assistance case identity and versions are required.");
        }
        if (estimatedLossPaise != null && estimatedLossPaise < 0 || remainingGapPaise != null && remainingGapPaise < 0) {
            throw new IllegalArgumentException("Assistance case totals cannot be negative.");
        }
        receipts = List.copyOf(receipts);
    }

    public AssistanceCase withCorrectionPending(String correctionId) {
        return new AssistanceCase(caseId, workerId, programId, periodId, status,
                Math.addExact(caseVersion, 1), calculationRevision, estimatedLossPaise,
                confirmedSupportPaise, remainingGapPaise, receipts, correctionId, siteId, orgId, reviewerId, Instant.now());
    }

    public AssistanceCase afterCorrection(Long updatedLossPaise, int updatedRevision) {
        Long gap = updatedLossPaise == null ? null : Math.max(0L, updatedLossPaise - confirmedSupportPaise);
        return new AssistanceCase(caseId, workerId, programId, periodId, status,
                Math.addExact(caseVersion, 1), updatedRevision, updatedLossPaise,
                confirmedSupportPaise, gap, receipts, null, siteId, orgId, reviewerId, Instant.now());
    }
}
