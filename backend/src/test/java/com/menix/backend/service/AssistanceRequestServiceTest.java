package com.menix.backend.service;

import com.menix.backend.dto.AssistanceRequestRequest;
import com.menix.backend.dto.ImpactResponse;
import com.menix.backend.enums.ActorRole;
import com.menix.backend.enums.AssistanceStatus;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.model.AssistanceCase;
import com.menix.backend.model.AssistanceProgramme;
import com.menix.backend.model.CaseCreationResult;
import com.menix.backend.model.IncomeLossBreakdown;
import com.menix.backend.repository.ShramShieldRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AssistanceRequestServiceTest {
    private final ShramShieldRepository repository = mock(ShramShieldRepository.class);
    private final ImpactService impactService = mock(ImpactService.class);
    private final IdempotencyRegistry idempotency = new IdempotencyRegistry();
    private final AssistanceRequestService service = new AssistanceRequestService(repository, impactService, idempotency);

    @Test
    void createsOneCaseFromCurrentVerifiedImpactAndReplaysTheSameResult() {
        ActorPrincipal actor = new ActorPrincipal("demo-worker-W001", ActorRole.WORKER, "W001", "A");
        AssistanceRequestRequest request = new AssistanceRequestRequest("P001", "DEC2026", 1);
        AssistanceProgramme programme = new AssistanceProgramme("P001", "Winter support", "DEC2026", "December 2026",
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-31T23:59:59Z"), true);
        when(repository.findProgrammes("DEC2026")).thenReturn(List.of(programme));
        when(repository.findCase("W001", "P001", "DEC2026")).thenReturn(Optional.empty());
        when(impactService.impact(actor, "P001", "DEC2026")).thenReturn(new ImpactResponse("W001", "P001", "DEC2026",
                null, 1, 15, 15, 15, 0, 1_200_000L, 0, 1_200_000L, "INR", true, Instant.now()));
        when(repository.nextCaseId()).thenReturn("REQ-001");
        IncomeLossBreakdown line = new IncomeLossBreakdown("S01", 480, 80_000L, 0L, 80_000L, "LOSS", "synthetic", List.of());
        when(impactService.snapshotLines(actor, "DEC2026")).thenReturn(List.of(line));
        when(repository.createCaseWithRevision(any(), any())).thenAnswer(invocation ->
                new CaseCreationResult(invocation.getArgument(0), true));

        var created = service.submit(actor, request, "assistance-request-001");
        var replay = service.submit(actor, request, "assistance-request-001");

        assertEquals("CREATED", created.resolution());
        assertEquals("REQ-001", created.caseId());
        assertEquals(AssistanceStatus.SUBMITTED, created.status());
        assertEquals(1_200_000L, created.estimatedLossPaise());
        assertEquals(created, replay);
        assertTrue(idempotency.wasReplay());
        verify(repository, times(1)).createCaseWithRevision(any(), any());
    }
}
