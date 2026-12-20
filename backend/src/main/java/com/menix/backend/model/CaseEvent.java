package com.menix.backend.model;

import com.menix.backend.enums.AssistanceStatus;
import java.time.Instant;
import java.util.UUID;

public record CaseEvent(String eventId, String action, AssistanceStatus status, int caseVersion,
                        int calculationRevision, Instant occurredAt, String reason, String correctionId,
                        String receiptId, Totals before, Totals after) {
    public record Totals(AssistanceStatus status, int calculationRevision, Long estimatedLossPaise,
                         long confirmedSupportPaise, Long remainingGapPaise) {
        static Totals of(AssistanceCase c) {
            return c == null ? null : new Totals(c.status(), c.calculationRevision(), c.estimatedLossPaise(),
                    c.confirmedSupportPaise(), c.remainingGapPaise());
        }
    }

    public static CaseEvent of(AssistanceCase previous, AssistanceCase next, String action, String reason,
                               String correction, AssistanceReceipt receipt) {
        return new CaseEvent("EVT-" + UUID.randomUUID(), action, next.status(), next.caseVersion(),
                next.calculationRevision(), next.updatedAt(), reason, correction,
                receipt == null ? null : receipt.receiptId(), Totals.of(previous), Totals.of(next));
    }
}
