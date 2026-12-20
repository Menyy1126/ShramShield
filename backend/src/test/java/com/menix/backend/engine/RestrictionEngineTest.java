package com.menix.backend.engine;

import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.PayStatus;
import com.menix.backend.enums.RestrictionClassification;
import com.menix.backend.model.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RestrictionEngineTest {
    private final RestrictionEngine engine = new RestrictionEngine();
    private final Worksite site = new Worksite("A", "Z1", "D1", "BUILDING", Set.of("EXCAVATION"), "K01", List.of(), 1);

    @Test
    void overlappingAndDuplicateOrdersProduceOneAffectedUnionAndKeepBothReferences() {
        Shift shift = shift("09:00", "17:00", "EXCAVATION");
        Restriction first = restriction("SIM-A", 1, "09:00", "13:00", "EXCAVATION", EvidenceStatus.VERIFIED, false, 1);
        Restriction second = restriction("SIM-B", 1, "11:00", "15:00", "EXCAVATION", EvidenceStatus.VERIFIED, false, 2);
        var result = engine.evaluate(shift, site, List.of(first, second, first), at("08:00"));
        assertEquals(RestrictionClassification.AFFECTED, result.classification());
        assertEquals(360, result.affectedMinutes());
        assertEquals(2, result.applicableOrders().size());
    }

    @Test
    void activityCategoryAndZoneMismatchDoNotCauseDisruption() {
        Shift shift = shift("09:00", "17:00", "PAINTING");
        Worksite otherActivity = new Worksite("A", "Z1", "D1", "BUILDING", Set.of("EXCAVATION", "PAINTING"), "K01", List.of(), 1);
        var result = engine.evaluate(shift, otherActivity,
                List.of(restriction("SIM-A", 1, "09:00", "15:00", "EXCAVATION", EvidenceStatus.VERIFIED, false, 1)), at("08:00"));
        assertEquals(RestrictionClassification.UNAFFECTED, result.classification());
    }

    @Test
    void unknownWorksiteCategoryAndRestrictionOutsideTheShiftRemainPendingOrUnaffected() {
        Shift shift = shift("09:00", "17:00", "EXCAVATION");
        Worksite unknown = new Worksite("A", "Z1", "D1", "UNKNOWN", Set.of("EXCAVATION"), "K01", List.of(), 1);
        var pending = engine.evaluate(shift, unknown,
                List.of(restriction("SIM-A", 1, "09:00", "15:00", "EXCAVATION", EvidenceStatus.VERIFIED, false, 1)), at("08:00"));
        assertEquals(RestrictionClassification.PENDING_REVIEW, pending.classification());
        var outside = engine.evaluate(shift, site,
                List.of(restriction("SIM-B", 1, "17:00", "18:00", "EXCAVATION", EvidenceStatus.VERIFIED, false, 1)), at("08:00"));
        assertEquals(RestrictionClassification.UNAFFECTED, outside.classification());
    }

    @Test
    void verifiedExemptionAndMissingWorksiteHaveDistinctSafeOutcomes() {
        Worksite exempt = new Worksite("A", "Z1", "D1", "BUILDING", Set.of("EXCAVATION"), "K01",
                List.of(new WorksiteExemption("SIM-A", 1, "CLAUSE-1", "SIM-EXEMPT-1", true)), 1);
        var order = restriction("SIM-A", 1, "09:00", "15:00", "EXCAVATION", EvidenceStatus.VERIFIED, false, 1);
        assertEquals(RestrictionClassification.EXEMPT, engine.evaluate(shift("09:00", "17:00", "EXCAVATION"), exempt,
                List.of(order), at("08:00")).classification());
        assertEquals(RestrictionClassification.PENDING_REVIEW, engine.evaluate(shift("09:00", "17:00", "EXCAVATION"), null,
                List.of(order), at("08:00")).classification());
    }

    @Test
    void pendingOrdersAmendmentsAndRevocationAreAppliedByPublishedRevision() {
        Shift shift = shift("09:00", "17:00", "EXCAVATION");
        Restriction pending = restriction("SIM-A", 1, "09:00", "15:00", "EXCAVATION", EvidenceStatus.PENDING_REVIEW, false, 1);
        assertEquals(RestrictionClassification.PENDING_REVIEW,
                engine.evaluate(shift, site, List.of(pending), at("08:00")).classification());

        Restriction amendment = new Restriction("SIM-A", List.of(
                revision("SIM-A", 1, "09:00", "15:00", EvidenceStatus.VERIFIED, false, 1),
                revision("SIM-A", 2, "11:00", "12:00", EvidenceStatus.VERIFIED, false, 2)));
        assertEquals(60, engine.evaluate(shift, site, List.of(amendment), at("03:00")).affectedMinutes());
        Restriction revoked = new Restriction("SIM-A", List.of(revision("SIM-A", 2, "09:00", "15:00", EvidenceStatus.VERIFIED, true, 1)));
        assertEquals(RestrictionClassification.UNAFFECTED,
                engine.evaluate(shift, site, List.of(revoked), at("08:00")).classification());
    }

    @Test
    void partialDayRestrictionExcludesUnpaidBreakMinutes() {
        Shift shift = new Shift("S1", "W001", "A", "EXCAVATION", LocalDate.parse("2026-12-20"),
                interval("09:00", "17:00"), List.of(interval("12:00", "13:00")), false,
                List.of(new WageAllocation(interval("09:00", "17:00"), 80_000)), 1,
                new AttendanceEvidence(EvidenceStatus.VERIFIED, true, true,
                        List.of(interval("09:00", "12:00"), interval("13:00", "17:00")), PayStatus.UNPAID, 0L));
        var restriction = restriction("SIM-A", 1, "09:00", "15:00", "EXCAVATION", EvidenceStatus.VERIFIED, false, 1);
        assertEquals(300, engine.evaluate(shift, site, List.of(restriction), at("08:00")).affectedMinutes());
    }

    private Restriction restriction(String id, int revision, String start, String end, String activity,
                                    EvidenceStatus status, boolean revoked, int publishedHour) {
        RestrictionRevision rev = revision(id, revision, start, end, status, revoked, publishedHour);
        if (!activity.equals("EXCAVATION")) rev = new RestrictionRevision(id, revision, "Synthetic", "SIM-REF-" + id,
                at("01:00"), interval(start, end), "Z1", null, Set.of(activity), Set.of("BUILDING"), status, revoked);
        return new Restriction(id, List.of(rev));
    }
    private RestrictionRevision revision(String id, int revision, String start, String end,
                                         EvidenceStatus status, boolean revoked, int publishedHour) {
        return new RestrictionRevision(id, revision, "Synthetic", "SIM-REF-" + id,
                at(String.format("%02d:00", publishedHour)), interval(start, end), "Z1", null,
                Set.of("EXCAVATION"), Set.of("BUILDING"), status, revoked);
    }
    private Shift shift(String start, String end, String activity) {
        TimeInterval interval = interval(start, end);
        return new Shift("S1", "W001", "A", activity, LocalDate.parse("2026-12-20"), interval, List.of(), false,
                List.of(new WageAllocation(interval, 80_000)), 1,
                new AttendanceEvidence(EvidenceStatus.VERIFIED, true, true, List.of(interval), PayStatus.UNPAID, 0L));
    }
    private TimeInterval interval(String start, String end) {
        return new TimeInterval(at(start), at(end));
    }
    private Instant at(String time) { return Instant.parse("2026-12-20T" + time + ":00Z"); }
}
