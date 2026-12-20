package com.menix.backend.engine;

import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.PayStatus;
import com.menix.backend.enums.RestrictionClassification;
import com.menix.backend.model.AssistanceReceipt;
import com.menix.backend.model.ImpactAssessment;
import com.menix.backend.model.IncomeLossBreakdown;
import com.menix.backend.model.RestrictionAssessment;
import com.menix.backend.model.Shift;
import com.menix.backend.model.TimeInterval;
import com.menix.backend.model.WageAllocation;
import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class IncomeLossEngine {
    public IncomeLossBreakdown assess(Shift shift, RestrictionAssessment restriction) {
        if (restriction.classification() == RestrictionClassification.EXEMPT) {
            return breakdown(shift, 0, 0L, 0L, 0L, "VERIFIED_EXEMPTION",
                    "The worksite exemption was verified; no restriction-related loss is counted.", restriction);
        }
        if (restriction.classification() == RestrictionClassification.UNAFFECTED) {
            return breakdown(shift, 0, 0L, 0L, 0L, "NO_APPLICABLE_RESTRICTION",
                    "No applicable construction restriction affected this shift.", restriction);
        }
        if (restriction.classification() == RestrictionClassification.PENDING_REVIEW) {
            return breakdown(shift, IntervalMerger.minutes(restriction.affectedIntervals()), null, null, null, "RESTRICTION_VERIFICATION_PENDING",
                    "Restriction evidence is pending, so loss cannot yet be determined.", restriction);
        }

        List<TimeInterval> cancelledUnion = IntervalMerger.intersect(
                restriction.affectedIntervals(), shift.attendance().cancelledIntervals());
        int minutes = IntervalMerger.minutes(cancelledUnion);
        if (minutes == 0) {
            if (shift.regularHoliday()) {
                return breakdown(shift, 0, 0L, 0L, 0L, "REGULAR_HOLIDAY",
                        "A regular holiday is excluded from restriction-related lost work.", restriction);
            }
            if (!shift.attendance().cancellationConfirmed()) {
                return breakdown(shift, 0, null, null, null, "CANCELLATION_UNVERIFIED",
                        "Attendance or work cancellation needs verification before loss can be estimated.", restriction);
            }
            return breakdown(shift, 0, 0L, 0L, 0L, "NO_VERIFIED_CANCELLED_TIME",
                    "No verified cancelled working time overlaps the restriction.", restriction);
        }
        if (shift.regularHoliday()) {
            return breakdown(shift, minutes, 0L, 0L, 0L, "REGULAR_HOLIDAY",
                    "A regular holiday is excluded from restriction-related lost work.", restriction);
        }
        if (shift.attendance().attendanceStatus() != EvidenceStatus.VERIFIED
                || !shift.attendance().cancellationConfirmed() || !shift.attendance().paymentVerified()) {
            return breakdown(shift, minutes, null, null, null, "PAYMENT_OR_CANCELLATION_EVIDENCE_PENDING",
                    "Payment or cancelled-work evidence needs verification before loss can be estimated.", restriction);
        }

        try {
            long expected = proratedScheduledPay(shift.wageAllocations(), cancelledUnion, shift.breaks());
            Long retained = shift.attendance().retainedPayPaise();
            if (shift.attendance().payStatus() == PayStatus.UNKNOWN) {
                return breakdown(shift, minutes, expected, retained, null, "PAYMENT_EVIDENCE_MISSING",
                        "Payment information for the cancelled hours needs verification.", restriction);
            }
            if (retained == null) {
                if (shift.attendance().payStatus() == PayStatus.UNPAID) retained = 0L;
                else return breakdown(shift, minutes, expected, null, null, "PAYMENT_EVIDENCE_MISSING",
                            "Payment information for the cancelled hours needs verification.", restriction);
            }
            if (retained > expected || (shift.attendance().payStatus() == PayStatus.UNPAID && retained != 0)
                    || (shift.attendance().payStatus() == PayStatus.PAID && retained < expected)) {
                return breakdown(shift, minutes, expected, retained, null, "PAYMENT_AMOUNT_REQUIRES_REVIEW",
                        "Reported payment does not consistently cover the verified cancelled hours; manual review is required.", restriction);
            }
            long loss = Math.max(0L, Math.subtractExact(expected, retained));
            String code = loss == 0 ? "CANCELLED_TIME_PAID" : "RESTRICTION_CANCELLED_UNPAID";
            String text = loss == 0 ? "Verified pay covers the cancelled hours; no income loss is counted."
                    : "Loss is the prorated scheduled pay for verified cancelled hours less pay retained for those hours.";
            return breakdown(shift, minutes, expected, retained, loss, code, text, restriction);
        } catch (ArithmeticException | IllegalArgumentException invalid) {
            return breakdown(shift, minutes, null, null, null, "WAGE_DATA_REQUIRES_REVIEW",
                    "Wage allocations do not fully and consistently cover cancelled work; manual review is required.", restriction);
        }
    }

    public ImpactAssessment assessImpact(String workerId, String programId, String periodId, String caseId,
                                         int revision, List<IncomeLossBreakdown> lines,
                                         List<AssistanceReceipt> receipts, Instant snapshotAt) {
        Map<String, IncomeLossBreakdown> uniqueLines = new java.util.TreeMap<>();
        for (IncomeLossBreakdown line : lines.stream().sorted(java.util.Comparator.comparing(IncomeLossBreakdown::shiftId)).toList()) {
            IncomeLossBreakdown existing = uniqueLines.putIfAbsent(line.shiftId(), line);
            if (existing != null && !existing.equals(line)) {
                throw new IllegalArgumentException("Conflicting duplicate shift results: " + line.shiftId());
            }
        }
        long support = 0;
        Set<String> references = new HashSet<>();
        for (AssistanceReceipt receipt : receipts) {
            String ref = receipt.providerId() + "\u0000" + receipt.providerReference();
            if (!references.add(ref)) throw new IllegalArgumentException("Duplicate assistance receipt reference.");
            if (receipt.verified()) support = Math.addExact(support, receipt.amountPaise());
        }
        int restrictionAffected = (int) uniqueLines.values().stream()
                .filter(line -> line.restrictionAffectedMinutes() > 0).count();
        int verifiedUnpaid = (int) uniqueLines.values().stream()
                .filter(line -> line.lossPaise() != null && line.lossPaise() > 0).count();
        int pending = (int) uniqueLines.values().stream().filter(line -> line.lossPaise() == null).count();
        Long loss = null;
        Long gap = null;
        if (pending == 0) {
            long total = 0;
            for (IncomeLossBreakdown line : uniqueLines.values()) total = Math.addExact(total, line.lossPaise());
            loss = total;
            gap = Math.max(0L, Math.subtractExact(loss, support));
        }
        return new ImpactAssessment(workerId, programId, periodId, caseId, revision, restrictionAffected,
                verifiedUnpaid, pending,
                loss, support, gap, "INR", pending == 0 && loss > 0 && caseId == null,
                snapshotAt, List.copyOf(uniqueLines.values()));
    }

    /** Exact rational sum, rounded HALF_UP once after all wage-rate segments are added. */
    public long proratedScheduledPay(List<WageAllocation> wages, List<TimeInterval> eligibleIntervals) {
        return proratedScheduledPay(wages, eligibleIntervals, List.of());
    }

    /** Wage allocation totals are apportioned over paid working minutes, excluding unpaid breaks. */
    public long proratedScheduledPay(List<WageAllocation> wages, List<TimeInterval> eligibleIntervals,
                                     List<TimeInterval> unpaidBreaks) {
        if (wages.isEmpty()) throw new IllegalArgumentException("Wage information is missing.");
        List<TimeInterval> eligible = IntervalMerger.merge(eligibleIntervals);
        BigInteger numerator = BigInteger.ZERO;
        BigInteger denominator = BigInteger.ONE;
        for (WageAllocation wage : wages) {
            long minutes = 0;
            List<TimeInterval> paidWageIntervals = IntervalMerger.subtract(List.of(wage.interval()), unpaidBreaks);
            for (TimeInterval interval : eligible) {
                for (TimeInterval paidInterval : paidWageIntervals) {
                    var overlap = paidInterval.intersection(interval);
                    if (overlap.isPresent()) minutes = Math.addExact(minutes, overlap.get().durationMinutesExact());
                }
            }
            if (minutes == 0) continue;
            long wageMinutes = IntervalMerger.minutes(paidWageIntervals);
            if (wageMinutes <= 0) throw new IllegalArgumentException("Invalid wage interval.");
            BigInteger nextDenominator = BigInteger.valueOf(wageMinutes);
            BigInteger nextNumerator = BigInteger.valueOf(wage.scheduledPayPaise()).multiply(BigInteger.valueOf(minutes));
            BigInteger common = denominator.multiply(nextDenominator).divide(denominator.gcd(nextDenominator));
            numerator = numerator.multiply(common.divide(denominator))
                    .add(nextNumerator.multiply(common.divide(nextDenominator)));
            denominator = common;
        }
        for (TimeInterval interval : eligible) {
            long wageCoveredMinutes = 0;
            for (WageAllocation wage : wages) {
                for (TimeInterval paidInterval : IntervalMerger.subtract(List.of(wage.interval()), unpaidBreaks)) {
                    var overlap = paidInterval.intersection(interval);
                    if (overlap.isPresent()) wageCoveredMinutes = Math.addExact(wageCoveredMinutes, overlap.get().durationMinutesExact());
                }
            }
            if (wageCoveredMinutes != interval.durationMinutesExact()) {
                throw new IllegalArgumentException("Wage allocations do not cover all eligible cancelled minutes.");
            }
        }
        BigInteger[] division = numerator.divideAndRemainder(denominator);
        BigInteger rounded = division[1].shiftLeft(1).compareTo(denominator) >= 0
                ? division[0].add(BigInteger.ONE) : division[0];
        return rounded.longValueExact();
    }

    private IncomeLossBreakdown breakdown(Shift shift, int minutes, Long expected, Long retained, Long loss,
                                          String code, String explanation, RestrictionAssessment restriction) {
        int affectedMinutes = restriction.classification() == com.menix.backend.enums.RestrictionClassification.AFFECTED
                || restriction.classification() == com.menix.backend.enums.RestrictionClassification.PENDING_REVIEW
                ? restriction.affectedMinutes() : 0;
        return new IncomeLossBreakdown(shift.shiftId(), affectedMinutes, minutes, expected, retained, loss,
                code, explanation, restriction.applicableOrders());
    }
}
