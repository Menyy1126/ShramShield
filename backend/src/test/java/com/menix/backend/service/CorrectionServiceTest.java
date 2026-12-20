package com.menix.backend.service;

import com.menix.backend.dto.CorrectionReviewRequest;
import com.menix.backend.engine.IncomeLossEngine;
import com.menix.backend.engine.RestrictionEngine;
import com.menix.backend.enums.*;
import com.menix.backend.model.*;
import com.menix.backend.repository.ShramShieldRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorrectionServiceTest {
    @Mock private ShramShieldRepository repository;
    private CorrectionService service;
    private final Map<String, Shift> shifts = new HashMap<>();
    private final AtomicReference<AssistanceCase> caseRef = new AtomicReference<>();
    private final AtomicReference<Correction> correctionRef = new AtomicReference<>();
    private final List<CalculationRevision> revisions = new ArrayList<>();

    @BeforeEach
    void setUp() {
        var incomeLossEngine = new IncomeLossEngine();
        service = new CorrectionService(repository, new ImpactService(repository, new RestrictionEngine(), incomeLossEngine),
                incomeLossEngine, new IdempotencyRegistry());
        Worker worker = new Worker("W001", "Ramesh", "construction_worker", Set.of("excavation"), "A", 80_000, "hi", 1);
        caseRef.set(new AssistanceCase("REQ-001", "W001", "P001", "DEC2026", AssistanceStatus.SUPPORT_RECORDED,
                5, 1, 1_200_000L, 500_000L, 700_000L,
                List.of(new AssistanceReceipt("RC1", "SIM-PROVIDER", "SIM-1", 500_000, LocalDate.parse("2026-12-20"), true)), "COR-001"));
        Worksite site = new Worksite("A", "Z1", "D1", "BUILDING", Set.of("EXCAVATION"), "K01", List.of(), 1);
        RestrictionRevision revision = new RestrictionRevision("SIM-A", 1, "Synthetic authority", "SIM-REF-A",
                Instant.parse("2026-11-30T00:00:00Z"),
                new TimeInterval(Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2027-01-01T00:00:00Z")),
                "Z1", "D1", Set.of("EXCAVATION"), Set.of("BUILDING"), EvidenceStatus.VERIFIED, false);
        List<Restriction> restrictions = List.of(new Restriction("SIM-A", List.of(revision)));
        List<CorrectionChange> changes = List.of(
                new CorrectionChange("S14", 1, CorrectionChangeType.PAYMENT_STATUS, PayStatus.PAID, 80_000L, null, null, null, null, null),
                new CorrectionChange("S15", 1, CorrectionChangeType.PAYMENT_STATUS, PayStatus.PAID, 80_000L, null, null, null, null, null));
        correctionRef.set(new Correction("COR-001", "REQ-001", "demo-worker-W001", null, CorrectionStatus.PENDING,
                1, 1, null, 5, "Contractor confirmed payment.", null, Instant.parse("2026-12-20T09:00:00Z"), null, changes));
        for (int day = 1; day <= 15; day++) {
            String id = String.format("S%02d", day);
            Instant start = Instant.parse(String.format("2026-12-%02dT08:00:00Z", day));
            TimeInterval interval = new TimeInterval(start, start.plusSeconds(8 * 3600L));
            shifts.put(id, new Shift(id, "W001", "A", "EXCAVATION", LocalDate.of(2026, 12, day), interval,
                    List.of(), false, List.of(new WageAllocation(interval, 80_000)), 1,
                    new AttendanceEvidence(EvidenceStatus.VERIFIED, true, true, List.of(interval), PayStatus.UNPAID, 0L)));
        }
        revisions.clear();
        revisions.add(new CalculationRevision("REQ-001", 1, 15, 15, 0, 1_200_000L, 500_000L, 700_000L,
                Instant.parse("2026-12-20T04:45:00Z"), "Original snapshot", shifts.values().stream().map(shift ->
                new IncomeLossBreakdown(shift.shiftId(), 480, 80_000L, 0L, 80_000L, "LOSS", "original loss", List.of())).toList()));
        lenient().when(repository.findWorker("W001")).thenReturn(Optional.of(worker));
        lenient().when(repository.findCaseById("REQ-001")).thenAnswer(ignored -> Optional.of(caseRef.get()));
        lenient().when(repository.findCase("W001", "P001", "DEC2026")).thenAnswer(ignored -> Optional.of(caseRef.get()));
        lenient().when(repository.findProgrammes("DEC2026")).thenReturn(List.of(new AssistanceProgramme(
                "P001", "Winter support", "DEC2026", "December 2026",
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-31T23:59:59Z"), true)));
        lenient().when(repository.findCorrection("COR-001")).thenAnswer(ignored -> Optional.of(correctionRef.get()));
        lenient().when(repository.findShift(eq("W001"), anyString())).thenAnswer(invocation -> Optional.ofNullable(shifts.get(invocation.getArgument(1))));
        lenient().when(repository.findShifts("W001", "DEC2026")).thenAnswer(ignored -> shifts.values().stream().toList());
        lenient().when(repository.findWorksite("A")).thenReturn(Optional.of(site));
        lenient().when(repository.findRestrictions("A", "DEC2026")).thenReturn(restrictions);
        lenient().when(repository.findCalculationRevisions("REQ-001")).thenAnswer(ignored -> List.copyOf(revisions));
        lenient().doAnswer(invocation -> {
            List<Shift> changedShifts = invocation.getArgument(0);
            CalculationRevision updatedRevision = invocation.getArgument(1);
            AssistanceCase updatedCase = invocation.getArgument(2);
            Correction updatedCorrection = invocation.getArgument(3);
            changedShifts.forEach(shift -> shifts.put(shift.shiftId(), shift));
            if (updatedRevision != null) revisions.add(updatedRevision);
            caseRef.set(updatedCase);
            correctionRef.set(updatedCorrection);
            return null;
        }).when(repository).commitCorrection(any(), any(), any(), any());
    }

    @Test
    void independentVerificationPreservesOriginalRevisionAndReducesLossBy160000Paise() {
        var response = service.review(new ActorPrincipal("demo-coordinator-R01", ActorRole.COORDINATOR, null, "A"),
                "COR-001", new CorrectionReviewRequest(CorrectionDecision.VERIFY, 5,
                        "Verified against synthetic payroll evidence.", "SIM-PAYROLL-14-15"),
                "\"correction-1\"", "review-key-001");

        assertEquals(1_200_000L, response.previousEstimatedLossPaise());
        assertEquals(1_040_000L, response.updatedEstimatedLossPaise());
        assertEquals(700_000L, response.previousRemainingGapPaise());
        assertEquals(540_000L, response.updatedRemainingGapPaise());
        assertEquals(160_000L, response.differencePaise());
        assertEquals(2, response.calculationRevision());
        assertEquals(6, response.caseVersion());
        assertEquals(List.of("S14", "S15"), response.changedShifts());
        assertEquals(2, revisions.size());
        assertEquals(1, revisions.getFirst().revision());
        assertEquals(1_200_000L, revisions.getFirst().estimatedLossPaise());
        assertEquals(2, revisions.getLast().revision());
        assertEquals(15, revisions.getLast().restrictionAffectedShifts());
        assertEquals(13, revisions.getLast().verifiedUnpaidShifts());
        assertEquals(500_000L, revisions.getLast().confirmedSupportPaise());
        assertEquals(2, shifts.get("S14").evidenceVersion());
        assertEquals(AssistanceStatus.SUPPORT_RECORDED, caseRef.get().status());
        assertEquals("COR-001", correctionRef.get().correctionId());
        assertEquals(CorrectionStatus.VERIFIED, correctionRef.get().status());

        var impact = new ImpactService(repository, new RestrictionEngine(), new IncomeLossEngine())
                .impact(new ActorPrincipal("demo-worker-W001", ActorRole.WORKER, "W001", "A"), "P001", "DEC2026");
        assertEquals(15, impact.restrictionAffectedShifts());
        assertEquals(15, impact.affectedShifts());
        assertEquals(13, impact.verifiedUnpaidShifts());
        assertEquals(1_040_000L, impact.estimatedLossPaise());
        assertEquals(500_000L, impact.confirmedSupportPaise());
        assertEquals(540_000L, impact.remainingGapPaise());
    }

    @Test
    void staleCaseVersionDoesNotApplyAnyShiftChange() {
        var failure = assertThrows(RuntimeException.class, () -> service.review(
                new ActorPrincipal("demo-coordinator-R01", ActorRole.COORDINATOR, null, "A"), "COR-001",
                new CorrectionReviewRequest(CorrectionDecision.VERIFY, 4, "stale", "SIM-1"),
                "\"correction-1\"", "review-key-stale"));
        assertTrue(failure.getMessage().toLowerCase().contains("case changed"));
        assertEquals(PayStatus.UNPAID, shifts.get("S14").attendance().payStatus());
        assertEquals(1, shifts.get("S14").evidenceVersion());
        assertEquals(1, revisions.size());
        verify(repository, never()).saveShift(any());
    }

    @Test
    void coordinatorOutsideTheWorkersAssignedSiteCannotReviewTheCorrection() {
        var failure = assertThrows(RuntimeException.class, () -> service.review(
                new ActorPrincipal("demo-coordinator-R02", ActorRole.COORDINATOR, null, "B"), "COR-001",
                new CorrectionReviewRequest(CorrectionDecision.VERIFY, 5, "review", "SIM-1"),
                "\"correction-1\"", "review-key-unassigned"));
        assertTrue(failure.getMessage().toLowerCase().contains("not found"));
        assertEquals(PayStatus.UNPAID, shifts.get("S14").attendance().payStatus());
        assertEquals(1, revisions.size());
        verify(repository, never()).commitCorrection(any(), any(), any(), any());
    }
}
