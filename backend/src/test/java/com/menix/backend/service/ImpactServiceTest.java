package com.menix.backend.service;

import com.menix.backend.engine.IncomeLossEngine;
import com.menix.backend.engine.RestrictionEngine;
import com.menix.backend.enums.ActorRole;
import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.PayStatus;
import com.menix.backend.model.*;
import com.menix.backend.repository.ShramShieldRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ImpactServiceTest {
    private final ShramShieldRepository repository = mock(ShramShieldRepository.class);
    private final ImpactService service = new ImpactService(repository, new RestrictionEngine(), new IncomeLossEngine());

    @Test
    void shiftWithUnverifiedCancellationHasPendingWireStatusAndUnknownLoss() {
        Worker worker = worker();
        AssistanceProgramme programme = programme();
        Worksite site = site();
        TimeInterval schedule = interval("09:00", "17:00");
        Shift shift = new Shift("S-PENDING", worker.workerId(), site.siteId(), "EXCAVATION", LocalDate.parse("2026-12-20"),
                schedule, List.of(), false, List.of(new WageAllocation(schedule, 80_000)), 1,
                new AttendanceEvidence(EvidenceStatus.PENDING_REVIEW, false, false, List.of(), PayStatus.UNKNOWN, null));
        Restriction order = restriction(1, "09:00", "17:00", at("08:00"));
        when(repository.findWorker(worker.workerId())).thenReturn(Optional.of(worker));
        when(repository.findProgrammes(programme.periodId())).thenReturn(List.of(programme));
        when(repository.findShifts(worker.workerId(), programme.periodId())).thenReturn(List.of(shift));
        when(repository.findWorksite(site.siteId())).thenReturn(Optional.of(site));
        when(repository.findRestrictions(site.siteId(), programme.periodId())).thenReturn(List.of(order));
        when(repository.findCase(worker.workerId(), programme.programId(), programme.periodId())).thenReturn(Optional.empty());

        var response = service.shifts(new ActorPrincipal("demo-worker", ActorRole.WORKER, worker.workerId(), site.siteId()),
                programme.programId(), programme.periodId(), "ALL", 20, null);

        assertEquals(1, response.items().size());
        assertEquals("AFFECTED", response.items().getFirst().classification());
        assertEquals(EvidenceStatus.PENDING_REVIEW, response.items().getFirst().verificationStatus());
        assertNull(response.items().getFirst().lossPaise());
    }

    @Test
    void restrictionReadReturnsOnlyLatestPublishedActiveRevision() {
        Worksite site = site();
        AssistanceProgramme programme = programme();
        Restriction order = new Restriction("SIM-A", List.of(
                restrictionRevision(1, "09:00", "17:00", at("08:00"), false),
                restrictionRevision(2, "10:00", "16:00", at("08:30"), false)));
        when(repository.findWorksite(site.siteId())).thenReturn(Optional.of(site));
        when(repository.findProgrammes(programme.periodId())).thenReturn(List.of(programme));
        when(repository.findRestrictions(site.siteId(), programme.periodId())).thenReturn(List.of(order));

        var response = service.restrictions(new ActorPrincipal("demo-coordinator", ActorRole.COORDINATOR, null, site.siteId()),
                site.siteId(), programme.periodId());

        assertEquals(1, response.items().size());
        assertEquals(2, response.items().getFirst().revision());
        assertEquals(at("10:00"), response.items().getFirst().effectiveFrom());
    }

    private Worker worker() { return new Worker("W001", "Synthetic worker", "construction_worker", Set.of("EXCAVATION"), "A", 80_000, "en", 1); }
    private Worksite site() { return new Worksite("A", "Z1", "D1", "BUILDING", Set.of("EXCAVATION"), "K01", List.of(), 1); }
    private AssistanceProgramme programme() {
        return new AssistanceProgramme("P001", "Winter support", "DEC2026", "December 2026",
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-12-15T00:00:00Z"), Instant.parse("2027-01-01T00:00:00Z"), true);
    }
    private Restriction restriction(int revision, String start, String end, Instant published) {
        return new Restriction("SIM-A", List.of(restrictionRevision(revision, start, end, published, false)));
    }
    private RestrictionRevision restrictionRevision(int revision, String start, String end, Instant published, boolean revoked) {
        return new RestrictionRevision("SIM-A", revision, "Synthetic authority", "SIM-REF-A", published,
                interval(start, end), "Z1", "D1", Set.of("EXCAVATION"), Set.of("BUILDING"), EvidenceStatus.VERIFIED, revoked);
    }
    private TimeInterval interval(String start, String end) { return new TimeInterval(at(start), at(end)); }
    private Instant at(String time) { return Instant.parse("2026-12-20T" + time + ":00Z"); }
}
