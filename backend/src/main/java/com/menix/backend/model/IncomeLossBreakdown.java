package com.menix.backend.model;

import java.util.List;

/** Per-shift explanation; null loss means evidence is insufficient, not zero loss. */
public record IncomeLossBreakdown(
        String shiftId,
        int restrictionAffectedMinutes,
        int eligibleCancelledMinutes,
        Long expectedCancelledPayPaise,
        Long retainedPayPaise,
        Long lossPaise,
        String reasonCode,
        String explanation,
        List<RestrictionReference> applicableOrders
) {
    public IncomeLossBreakdown(String shiftId, int eligibleCancelledMinutes, Long expectedCancelledPayPaise,
                               Long retainedPayPaise, Long lossPaise, String reasonCode, String explanation,
                               List<RestrictionReference> applicableOrders) {
        this(shiftId, eligibleCancelledMinutes, eligibleCancelledMinutes, expectedCancelledPayPaise,
                retainedPayPaise, lossPaise, reasonCode, explanation, applicableOrders);
    }

    public IncomeLossBreakdown {
        if (shiftId == null || shiftId.isBlank() || restrictionAffectedMinutes < 0 || eligibleCancelledMinutes < 0
                || reasonCode == null || explanation == null) {
            throw new IllegalArgumentException("Income breakdown fields are required.");
        }
        if ((expectedCancelledPayPaise != null && expectedCancelledPayPaise < 0)
                || (retainedPayPaise != null && retainedPayPaise < 0)
                || (lossPaise != null && lossPaise < 0)) {
            throw new IllegalArgumentException("Income values cannot be negative.");
        }
        applicableOrders = List.copyOf(applicableOrders);
    }
}
