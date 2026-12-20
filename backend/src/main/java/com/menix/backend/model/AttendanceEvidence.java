package com.menix.backend.model;

import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.PayStatus;

import java.util.List;

public record AttendanceEvidence(
        EvidenceStatus attendanceStatus,
        boolean cancellationConfirmed,
        boolean paymentVerified,
        List<TimeInterval> cancelledIntervals,
        PayStatus payStatus,
        Long retainedPayPaise
) {
    public AttendanceEvidence {
        if (attendanceStatus == null || payStatus == null) {
            throw new IllegalArgumentException("Attendance and pay statuses are required.");
        }
        if (retainedPayPaise != null && retainedPayPaise < 0) {
            throw new IllegalArgumentException("retainedPayPaise cannot be negative.");
        }
        cancelledIntervals = List.copyOf(cancelledIntervals);
    }

    public AttendanceEvidence withPayment(PayStatus updatedStatus, long retainedPaise) {
        return new AttendanceEvidence(EvidenceStatus.VERIFIED, cancellationConfirmed, true,
                cancelledIntervals, updatedStatus, retainedPaise);
    }
}
