package com.menix.backend.service;

import com.menix.backend.dto.WorkerProfileCreateRequest;
import com.menix.backend.dto.WorkerProfileResponse;
import com.menix.backend.dto.WorkerProfileUpdateRequest;
import com.menix.backend.enums.ActorRole;
import com.menix.backend.exception.DomainException;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.model.Worker;
import com.menix.backend.repository.ShramShieldRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
public class WorkerProfileService {
    private final ShramShieldRepository repository;
    private final IdempotencyRegistry idempotency;

    public WorkerProfileService(ShramShieldRepository repository, IdempotencyRegistry idempotency) {
        this.repository = repository;
        this.idempotency = idempotency;
    }

    public WorkerProfileResponse profile(ActorPrincipal actor) {
        requireWorker(actor);
        return profileResponse(worker(actor.workerId()));
    }

    public WorkerProfileResponse register(ActorPrincipal actor, WorkerProfileCreateRequest request, String key) {
        requireWorker(actor);
        return idempotency.execute(actor, "POST:/api/v1/me", key, null, request, WorkerProfileResponse.class, () -> {
            if (repository.findWorker(actor.workerId()).isPresent()) {
                throw conflict("PROFILE_EXISTS", "A profile is already registered for this identity.");
            }
            if (!Set.of("en", "hi").contains(request.preferredLanguage())) {
                throw bad("INVALID_LANGUAGE", "preferredLanguage must be en or hi.");
            }
            Worker created = new Worker(actor.workerId(), request.displayName(), request.occupation(), request.skillCodes(),
                    actor.siteId(), request.dailyWagePaise(), request.preferredLanguage(), 1);
            return profileResponse(repository.saveWorker(created));
        });
    }

    public WorkerProfileResponse update(ActorPrincipal actor, WorkerProfileUpdateRequest request,
                                        String ifMatch, String key) {
        requireWorker(actor);
        if (request.preferredLanguage() == null && request.skillCodes() == null) {
            throw bad("EMPTY_UPDATE", "At least one supported profile preference is required.");
        }
        return idempotency.execute(actor, "PATCH:/api/v1/me", key, ifMatch, request, WorkerProfileResponse.class, () -> {
            Worker current = worker(actor.workerId());
            requireEtag(ifMatch, current.profileVersion());
            String language = request.preferredLanguage() == null ? current.preferredLanguage() : request.preferredLanguage();
            Set<String> skills = request.skillCodes() == null ? current.skillCodes() : request.skillCodes();
            if (!Set.of("en", "hi").contains(language)) throw bad("INVALID_LANGUAGE", "preferredLanguage must be en or hi.");
            if (skills.stream().anyMatch(skill -> skill == null || skill.isBlank())) {
                throw bad("INVALID_SKILL", "skillCodes must contain nonblank values.");
            }
            Worker updated = current.withPreferences(Set.copyOf(skills), language);
            return profileResponse(repository.saveWorker(updated));
        });
    }

    private WorkerProfileResponse profileResponse(Worker worker) {
        return new WorkerProfileResponse(worker.workerId(), worker.displayName(), worker.occupation(), worker.skillCodes(),
                new WorkerProfileResponse.SiteSummary(worker.siteId(), "Site " + worker.siteId()), worker.dailyWagePaise(),
                worker.preferredLanguage(), worker.profileVersion());
    }

    private Worker worker(String id) {
        return repository.findWorker(id).orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND,
                "PROFILE_NOT_FOUND", "Worker profile was not found."));
    }
    private void requireWorker(ActorPrincipal actor) {
        if (actor.role() != ActorRole.WORKER) throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "This action is not available to this role.");
    }
    private void requireEtag(String etag, int version) {
        if (etag == null || etag.isBlank()) throw bad("IF_MATCH_REQUIRED", "If-Match is required for this update.");
        if (!etag.equals("\"profile-" + version + "\"")) throw conflict("STALE_VERSION", "The profile changed. Reload before updating.");
    }
    private static DomainException bad(String code, String message) { return new DomainException(HttpStatus.BAD_REQUEST, code, message); }
    private static DomainException conflict(String code, String message) { return new DomainException(HttpStatus.CONFLICT, code, message); }
}
