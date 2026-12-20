package com.menix.backend.service;

import com.menix.backend.dto.WorkerProfileCreateRequest;
import com.menix.backend.dto.WorkerProfileUpdateRequest;
import com.menix.backend.enums.ActorRole;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.model.Worker;
import com.menix.backend.repository.ShramShieldRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WorkerProfileServiceTest {
    private final ShramShieldRepository repository = mock(ShramShieldRepository.class);
    private final IdempotencyRegistry idempotency = new IdempotencyRegistry();
    private final WorkerProfileService service = new WorkerProfileService(repository, idempotency);

    @Test
    void profileCreationIsBoundToServerIdentityAndIdempotent() {
        ActorPrincipal actor = new ActorPrincipal("demo-worker-W002", ActorRole.WORKER, "W002", "A");
        when(repository.findWorker("W002")).thenReturn(Optional.empty());
        when(repository.saveWorker(any())).thenAnswer(invocation -> invocation.getArgument(0));
        WorkerProfileCreateRequest request = new WorkerProfileCreateRequest("Synthetic worker", "construction_worker",
                Set.of("EXCAVATION"), 80_000, "hi");

        var created = service.register(actor, request, "profile-create-001");
        var replay = service.register(actor, request, "profile-create-001");

        assertEquals("W002", created.workerId());
        assertEquals("A", created.site().siteId());
        assertEquals(1, created.profileVersion());
        assertEquals(created, replay);
        assertTrue(idempotency.wasReplay());
        verify(repository, times(1)).saveWorker(any());
    }

    @Test
    void profileUpdateIncrementsVersionAndRejectsStaleEtag() {
        Worker current = new Worker("W001", "Synthetic worker", "construction_worker", Set.of("EXCAVATION"), "A", 80_000, "en", 1);
        AtomicReference<Worker> stored = new AtomicReference<>(current);
        when(repository.findWorker("W001")).thenAnswer(ignored -> Optional.of(stored.get()));
        when(repository.saveWorker(any())).thenAnswer(invocation -> {
            Worker updated = invocation.getArgument(0);
            stored.set(updated);
            return updated;
        });
        ActorPrincipal actor = new ActorPrincipal("demo-worker-W001", ActorRole.WORKER, "W001", "A");

        var updated = service.update(actor, new WorkerProfileUpdateRequest("hi", Set.of("MASONRY")),
                "\"profile-1\"", "profile-update-001");

        assertEquals(2, updated.profileVersion());
        assertEquals("hi", updated.preferredLanguage());
        assertEquals(Set.of("MASONRY"), updated.skillCodes());
        var stale = assertThrows(com.menix.backend.exception.DomainException.class, () -> service.update(actor,
                new WorkerProfileUpdateRequest(null, Set.of("PAINTING")), "\"profile-1\"", "profile-update-002"));
        assertEquals(409, stale.status().value());
        verify(repository, times(1)).saveWorker(any());
    }
}
