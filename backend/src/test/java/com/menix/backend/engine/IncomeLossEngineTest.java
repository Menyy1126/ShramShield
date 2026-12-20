package com.menix.backend.engine;

import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.PayStatus;
import com.menix.backend.enums.RestrictionClassification;
import com.menix.backend.model.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IncomeLossEngineTest {
    private final IncomeLossEngine engine = new IncomeLossEngine();

    @Test
    void partiallyCancelledShiftProratesWageAndDeductsOnlyCancelledHoursPay() {
        var result = engine.assess(shift(List.of(interval("09:00", "17:00")), PayStatus.PARTIAL, 10_000L),
                affected(List.of(interval("09:00", "13:00"))));
        assertEquals(40_000L, result.expectedCancelledPayPaise());
        assertEquals(10_000L, result.retainedPayPaise());
        assertEquals(30_000L, result.lossPaise());
    }

    @Test
    void overlappingRestrictionsDoNotIncreaseLossTwice() {
        var result = engine.assess(shift(List.of(interval("09:00", "17:00")), PayStatus.UNPAID, 0L),
                affected(List.of(interval("09:00", "13:00"), interval("11:00", "15:00"))));
        assertEquals(360, result.eligibleCancelledMinutes());
        assertEquals(60_000L, result.lossPaise());
    }

    @Test
    void halfShiftCancelledWithoutPayProducesFourHundredRupeesInPaise() {
        var result = engine.assess(shift(List.of(interval("09:00", "17:00")), PayStatus.UNPAID, 0L),
                affected(List.of(interval("09:00", "13:00"))));
        assertEquals(240, result.eligibleCancelledMinutes());
        assertEquals(40_000L, result.lossPaise());
    }

    @Test
    void fullyPaidExemptAndHolidayWorkHaveZeroVerifiedLoss() {
        assertEquals(0L, engine.assess(shift(List.of(interval("09:00", "17:00")), PayStatus.PAID, 80_000L),
                affected(List.of(interval("09:00", "17:00")))).lossPaise());
        assertEquals(0L, engine.assess(shift(List.of(interval("09:00", "17:00")), PayStatus.UNPAID, 0L),
                new RestrictionAssessment(RestrictionClassification.EXEMPT, List.of(), 0, List.of(), "EXEMPT", "exempt")).lossPaise());
        Shift holiday = new Shift("S1", "W001", "A", "EXCAVATION", LocalDate.parse("2026-12-20"),
                interval("09:00", "17:00"), List.of(), true, List.of(new WageAllocation(interval("09:00", "17:00"), 80_000)), 1,
                new AttendanceEvidence(EvidenceStatus.VERIFIED, true, true, List.of(interval("09:00", "17:00")), PayStatus.UNPAID, 0L));
        assertEquals(0L, engine.assess(holiday, affected(List.of(interval("09:00", "17:00")))).lossPaise());
    }

    @Test
    void missingEvidenceDoesNotBecomeZeroLoss() {
        Shift unknown = new Shift("S1", "W001", "A", "EXCAVATION", LocalDate.parse("2026-12-20"),
                interval("09:00", "17:00"), List.of(), false, List.of(), 1,
                new AttendanceEvidence(EvidenceStatus.PENDING_REVIEW, false, false, List.of(), PayStatus.UNKNOWN, null));
        var result = engine.assess(unknown, affected(List.of(interval("09:00", "17:00"))));
        assertNull(result.lossPaise());
        assertTrue(result.reasonCode().contains("UNVERIFIED") || result.reasonCode().contains("PENDING"));
    }

    @Test
    void unknownOrInconsistentPaymentAmountsRemainPending() {
        Shift unknownPay = shift(List.of(interval("09:00", "17:00")), PayStatus.UNKNOWN, 0L);
        var unknown = engine.assess(unknownPay, affected(List.of(interval("09:00", "17:00"))));
        assertNull(unknown.lossPaise());
        assertEquals("PAYMENT_EVIDENCE_MISSING", unknown.reasonCode());

        Shift overpaidCancelledTime = shift(List.of(interval("09:00", "17:00")), PayStatus.PARTIAL, 80_001L);
        var overpaid = engine.assess(overpaidCancelledTime, affected(List.of(interval("09:00", "17:00"))));
        assertNull(overpaid.lossPaise());
        assertEquals("PAYMENT_AMOUNT_REQUIRES_REVIEW", overpaid.reasonCode());
    }

    @Test
    void exactRationalWageSegmentsAreRoundedHalfUpOnce() {
        long rounded = engine.proratedScheduledPay(List.of(
                        new WageAllocation(interval("09:00", "12:00"), 10_001),
                        new WageAllocation(interval("12:00", "15:00"), 10_001)),
                List.of(interval("09:00", "10:30"), interval("12:00", "13:30")));
        assertEquals(10_001L, rounded);
        assertEquals(1L, engine.proratedScheduledPay(List.of(
                new WageAllocation(interval("09:00", "09:02"), 1)), List.of(interval("09:00", "09:01"))));
    }

    @Test
    void unpaidBreakIsExcludedFromTheWageProrationDenominator() {
        TimeInterval schedule = interval("09:00", "17:00");
        TimeInterval unpaidBreak = interval("12:00", "13:00");
        Shift withBreak = new Shift("S1", "W001", "A", "EXCAVATION", LocalDate.parse("2026-12-20"), schedule,
                List.of(unpaidBreak), false, List.of(new WageAllocation(schedule, 80_000)), 1,
                new AttendanceEvidence(EvidenceStatus.VERIFIED, true, true,
                        List.of(interval("09:00", "12:00"), interval("13:00", "14:00")), PayStatus.UNPAID, 0L));
        var result = engine.assess(withBreak, affected(List.of(interval("09:00", "12:00"), interval("13:00", "14:00"))));
        assertEquals(240, result.eligibleCancelledMinutes());
        assertEquals(45_714L, result.expectedCancelledPayPaise());
        assertEquals(45_714L, result.lossPaise());
    }

    @Test
    void duplicateShiftAndReceiptReferencesAreHandledSafelyAndExcessSupportIsPreserved() {
        var line = new IncomeLossBreakdown("S1", 480, 50_000L, 0L, 50_000L, "LOSS", "loss", List.of());
        var receipt = new AssistanceReceipt("RC1", "P1", "REF1", 70_000, LocalDate.parse("2026-12-20"), true);
        var impact = engine.assessImpact("W001", "P001", "DEC2026", null, 1, List.of(line, line),
                List.of(receipt), Instant.parse("2026-12-20T00:00:00Z"));
        assertEquals(50_000L, impact.estimatedLossPaise());
        assertEquals(1, impact.restrictionAffectedShifts());
        assertEquals(1, impact.verifiedUnpaidShifts());
        assertEquals(70_000L, impact.confirmedSupportPaise());
        assertEquals(0L, impact.remainingGapPaise());
        assertThrows(IllegalArgumentException.class,
                () -> engine.assessImpact("W001", "P001", "DEC2026", null, 1, List.of(line), List.of(receipt, receipt), Instant.now()));
    }

    @Test
    void conflictingDuplicateShiftAndWageCoverageGapsAreRejectedForReview() {
        var line = new IncomeLossBreakdown("S1", 480, 50_000L, 0L, 50_000L, "LOSS", "loss", List.of());
        var conflict = new IncomeLossBreakdown("S1", 240, 25_000L, 0L, 25_000L, "LOSS", "loss", List.of());
        assertThrows(IllegalArgumentException.class, () -> engine.assessImpact("W001", "P001", "DEC2026", null,
                1, List.of(line, conflict), List.of(), Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> engine.proratedScheduledPay(
                List.of(new WageAllocation(interval("09:00", "12:00"), 20_000)), List.of(interval("09:00", "13:00"))));
    }

    private RestrictionAssessment affected(List<TimeInterval> intervals) {
        return new RestrictionAssessment(RestrictionClassification.AFFECTED, intervals,
                IntervalMerger.minutes(IntervalMerger.merge(intervals)), List.of(), "ORDER", "verified order");
    }
    private Shift shift(List<TimeInterval> cancelled, PayStatus payStatus, Long retained) {
        TimeInterval schedule = interval("09:00", "17:00");
        return new Shift("S1", "W001", "A", "EXCAVATION", LocalDate.parse("2026-12-20"), schedule, List.of(), false,
                List.of(new WageAllocation(schedule, 80_000)), 1,
                new AttendanceEvidence(EvidenceStatus.VERIFIED, true, true, cancelled, payStatus, retained));
    }
    private TimeInterval interval(String start, String end) {
        return new TimeInterval(Instant.parse("2026-12-20T" + start + ":00Z"), Instant.parse("2026-12-20T" + end + ":00Z"));
    }
}
