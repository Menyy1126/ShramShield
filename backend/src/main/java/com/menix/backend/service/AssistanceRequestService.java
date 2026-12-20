package com.menix.backend.service;

import com.menix.backend.dto.AssistanceRequestRequest;
import com.menix.backend.dto.AssistanceRequestResponse;
import com.menix.backend.dto.ImpactResponse;
import com.menix.backend.enums.ActorRole;
import com.menix.backend.enums.AssistanceStatus;
import com.menix.backend.exception.DomainException;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.model.AssistanceCase;
import com.menix.backend.model.AssistanceProgramme;
import com.menix.backend.model.CalculationRevision;
import com.menix.backend.repository.ShramShieldRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class AssistanceRequestService {
    private final ShramShieldRepository repository;
    private final ImpactService impactService;
    private final IdempotencyRegistry idempotency;

    public AssistanceRequestService(ShramShieldRepository repository, ImpactService impactService,
                                    IdempotencyRegistry idempotency) {
        this.repository = repository;
        this.impactService = impactService;
        this.idempotency = idempotency;
    }

    public AssistanceRequestResponse submit(ActorPrincipal actor, AssistanceRequestRequest request, String key) {
        requireWorker(actor);
        return idempotency.execute(actor, "POST:/api/v1/assistance-requests", key,
                null, request, AssistanceRequestResponse.class, () -> {
                    AssistanceProgramme programme = repository.findProgrammes(request.periodId()).stream()
                            .filter(item -> item.programId().equals(request.programId())).findFirst()
                            .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "PROGRAMME_NOT_FOUND",
                                    "The programme period was not found."));
                    AssistanceCase existing = repository.findCase(actor.workerId(), request.programId(), request.periodId()).orElse(null);
                    ImpactResponse current = impactService.impact(actor, request.programId(), request.periodId());
                    if (!actor.programIds().contains(request.programId()) || (existing != null && !actor.permits(existing))) {
                        throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Programme unavailable.");
                    }
                    if (existing != null) return response("EXISTING", existing);
                    if (!programme.openAt(Instant.now())) throw conflict("PROGRAMME_CLOSED", "This programme period is not accepting requests.");
                    if (current.pendingShifts() > 0 || current.estimatedLossPaise() == null) {
                        throw conflict("EVIDENCE_PENDING", "Pending evidence must be resolved before requesting assistance.");
                    }
                    if (current.estimatedLossPaise() <= 0) throw conflict("NO_VERIFIED_LOSS", "A verified positive loss is required.");
                    if (request.calculationRevision() != current.calculationRevision()) {
                        throw conflict("STALE_CALCULATION", "The calculation changed; reload the current impact.");
                    }
                    String caseId = repository.nextCaseId();
                    AssistanceCase created = new AssistanceCase(caseId, actor.workerId(), request.programId(), request.periodId(),
                            AssistanceStatus.SUBMITTED, 1, current.calculationRevision(), current.estimatedLossPaise(),
                            0, current.estimatedLossPaise(), List.of(), null);
                    CalculationRevision revision = new CalculationRevision(caseId, current.calculationRevision(),
                            current.restrictionAffectedShifts(), current.verifiedUnpaidShifts(),
                            current.pendingShifts(), current.estimatedLossPaise(), 0, current.estimatedLossPaise(),
                            Instant.now(), "Case created from the current verified impact.",
                            impactService.snapshotLines(actor, request.periodId()));
                    var result = repository.createCaseWithRevision(created, revision);
                    return response(result.created() ? "CREATED" : "EXISTING", result.assistanceCase());
                });
    }

    private AssistanceRequestResponse response(String resolution, AssistanceCase assistanceCase) {
        return new AssistanceRequestResponse(resolution, assistanceCase.caseId(), assistanceCase.status(),
                assistanceCase.caseVersion(), assistanceCase.calculationRevision(), assistanceCase.estimatedLossPaise(),
                assistanceCase.confirmedSupportPaise(), assistanceCase.remainingGapPaise(), "INR");
    }

    private static void requireWorker(ActorPrincipal actor) {
        if (actor.role() != ActorRole.WORKER) throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "This action is not available to this role.");
    }
    private static DomainException conflict(String code, String message) { return new DomainException(HttpStatus.CONFLICT, code, message); }
}
