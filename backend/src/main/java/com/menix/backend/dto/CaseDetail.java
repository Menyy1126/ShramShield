package com.menix.backend.dto;
import com.menix.backend.enums.AssistanceStatus;
import com.menix.backend.model.IncomeLossBreakdown;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record CaseDetail(String caseId, String workerId, String workerDisplayName, String programId,
                         String periodId, AssistanceStatus status, int caseVersion, int calculationRevision,
                         Long estimatedLossPaise, long confirmedSupportPaise, Long remainingGapPaise,
                         String currency, String pendingCorrectionId, List<Receipt> receipts,
                         List<String> allowedActions, Instant updatedAt, String timelineSummary,
                         List<IncomeLossBreakdown> lines, List<Revision> revisions) {
    public record Receipt(String receiptId, long amountPaise, LocalDate receivedOn, boolean verified) {}
    public record Revision(int revision, int restrictionAffectedShifts, int verifiedUnpaidShifts,
                           Long estimatedLossPaise, Instant calculatedAt) {}
}
