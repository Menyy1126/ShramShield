package com.menix.backend.service;

import com.menix.backend.dto.*;
import com.menix.backend.enums.ActorRole;
import com.menix.backend.enums.AssistanceStatus;
import com.menix.backend.exception.DomainException;
import com.menix.backend.model.*;
import com.menix.backend.repository.ShramShieldRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import static com.menix.backend.enums.AssistanceStatus.*;

@Service
public class CaseService {
    private final ShramShieldRepository repo;
    private final IdempotencyRegistry operations;

    public CaseService(ShramShieldRepository repo, IdempotencyRegistry operations) {
        this.repo = repo;
        this.operations = operations;
    }

    private AssistanceCase owned(ActorPrincipal actor, String id) {
        return repo.findCaseById(id).filter(actor::permits).orElseThrow(() ->
                new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Case unavailable."));
    }

    public CaseDetail get(ActorPrincipal actor, String id) {
        return detail(actor, owned(actor, id));
    }

    public CasePage<CaseEvent> history(ActorPrincipal actor, String id, int limit, String cursor) {
        owned(actor, id);
        return CasePage.of(repo.history(id), limit, cursor, actor.subjectId() + "/history/" + id);
    }

    public CasePage<WorkerCaseSummary> mine(ActorPrincipal actor, String program, String period,
                                             AssistanceStatus filter, int limit, String cursor) {
        requireRole(actor, ActorRole.WORKER);
        if ((program == null) != (period == null) || period != null && period.isBlank()
                || program != null && program.isBlank())
            throw invalid("Provide a complete programme and period.");
        var rows = matchingCases(actor, program, period, filter);
        var page = CasePage.of(rows, limit, cursor,
                actor.subjectId() + "/worker/" + program + "/" + period + "/" + filter);
        return new CasePage<>(page.items().stream().map(c -> new WorkerCaseSummary(c.caseId(), c.programId(),
                c.periodId(), c.status(), c.caseVersion(), c.calculationRevision(), c.estimatedLossPaise(),
                c.confirmedSupportPaise(), c.remainingGapPaise())).toList(), page.nextCursor());
    }

    public CasePage<ReviewerCaseSummary> queue(ActorPrincipal actor, String period,
                                               AssistanceStatus filter, int limit, String cursor) {
        requireRole(actor, ActorRole.COORDINATOR);
        if (period == null || period.isBlank()) throw invalid("A period is required.");
        var rows = matchingCases(actor, null, period, filter);
        var page = CasePage.of(rows, limit, cursor, actor.subjectId() + "/reviewer/" + period + "/" + filter);
        return new CasePage<>(page.items().stream().map(c -> new ReviewerCaseSummary(c.caseId(),
                repo.findWorker(c.workerId()).map(worker -> worker.displayName()).orElse("Worker"),
                c.programId(), c.periodId(), c.status(), c.caseVersion(), c.calculationRevision(),
                c.estimatedLossPaise(), c.confirmedSupportPaise(), c.updatedAt())).toList(), page.nextCursor());
    }

    private List<AssistanceCase> matchingCases(ActorPrincipal actor, String program, String period,
                                                AssistanceStatus filter) {
        return repo.visibleCases(actor, period).stream().filter(actor::permits)
                .filter(c -> program == null || c.programId().equals(program))
                .filter(c -> filter == null || c.status() == filter)
                .sorted(Comparator.comparing(AssistanceCase::caseId)).toList();
    }

    private List<String> actions(ActorPrincipal actor, AssistanceCase c) {
        if (c.pendingCorrectionId() != null) return List.of();
        if (actor.role() == ActorRole.WORKER) {
            return switch (c.status()) {
                case SUBMITTED, UNDER_REVIEW, ACCEPTED, SUPPORT_RECORDED -> List.of("REPORT_CORRECTION");
                default -> List.of();
            };
        }
        return switch (c.status()) {
            case SUBMITTED -> List.of("START_REVIEW");
            case UNDER_REVIEW -> List.of("ACCEPT");
            case ACCEPTED, SUPPORT_RECORDED -> c.remainingGapPaise() > 0 ? List.of("RECORD_RECEIPT") : List.of();
            default -> List.of();
        };
    }

    private CaseDetail detail(ActorPrincipal actor, AssistanceCase c) {
        var revisions = repo.findCalculationRevisions(c.caseId()).stream()
                .filter(r -> r.revision() <= c.calculationRevision()).toList();
        var lines = revisions.stream().filter(r -> r.revision() == c.calculationRevision())
                .findFirst().map(CalculationRevision::breakdowns).orElseThrow();
        return new CaseDetail(c.caseId(), c.workerId(), repo.findWorker(c.workerId()).orElseThrow().displayName(),
                c.programId(), c.periodId(), c.status(), c.caseVersion(), c.calculationRevision(),
                c.estimatedLossPaise(), c.confirmedSupportPaise(), c.remainingGapPaise(), "INR", c.pendingCorrectionId(),
                c.receipts().stream().map(r -> new CaseDetail.Receipt(r.receiptId(), r.amountPaise(), r.receivedOn(), r.verified())).toList(),
                actions(actor, c), c.updatedAt(), c.status().name(), lines,
                revisions.stream().map(r -> new CaseDetail.Revision(r.revision(), r.restrictionAffectedShifts(),
                        r.verifiedUnpaidShifts(),
                        r.estimatedLossPaise(), r.calculatedAt())).toList());
    }

    public CaseDetail review(ActorPrincipal actor, String id, CaseReviewRequest body, String etag, String key) {
        requireRole(actor, ActorRole.COORDINATOR);
        return operations.execute(actor, "PATCH:cases/" + id + "/review", key, etag, body, CaseDetail.class, () -> {
            var before = check(actor, id, etag, body.action());
            var next = switch (body.action()) {
                case "START_REVIEW" -> UNDER_REVIEW;
                case "ACCEPT" -> ACCEPTED;
                default -> throw conflict("INVALID_TRANSITION");
            };
            if ("ACCEPT".equals(body.action()) && (body.evidenceRef() == null || body.evidenceRef().isBlank())) {
                throw invalid("An evidence reference is required to accept a case.");
            }
            var after = before.advance(next, null);
            String action = next == UNDER_REVIEW ? "REVIEW_STARTED" : next.name();
            repo.advance(before, after, CaseEvent.of(before, after, action, body.reason().trim(), null, null),
                    null, body.evidenceRef(), actor);
            return detail(actor, after);
        });
    }

    public CaseDetail receive(ActorPrincipal actor, String id, ReceiptRequest body, String etag, String key) {
        requireRole(actor, ActorRole.COORDINATOR);
        return operations.execute(actor, "POST:cases/" + id + "/receipts", key, etag, body, CaseDetail.class, () -> {
            var before = check(actor, id, etag, "RECORD_RECEIPT");
            if (body.receivedOn().isAfter(LocalDate.now(ZoneId.of("Asia/Kolkata")))) throw invalid("Future receipt date.");
            if (body.amountPaise() > before.remainingGapPaise()) throw conflict("RECONCILIATION_REQUIRED");
            var receipt = new AssistanceReceipt("RC-" + UUID.randomUUID(), body.providerId().toUpperCase(Locale.ROOT),
                    body.providerReference().trim().toUpperCase(Locale.ROOT), body.amountPaise(), body.receivedOn(), true);
            var after = before.advance(SUPPORT_RECORDED, receipt);
            repo.advance(before, after, CaseEvent.of(before, after, "RECEIPT_CONFIRMED", null, null, receipt),
                    receipt, body.evidenceRef(), actor);
            return detail(actor, after);
        });
    }

    private AssistanceCase check(ActorPrincipal actor, String id, String etag, String action) {
        var c = owned(actor, id);
        if (etag == null || etag.isBlank()) throw invalid("If-Match is required.");
        if (!etag.equals("\"case-" + c.caseVersion() + "\"")) throw conflict("STALE_VERSION");
        if (!actions(actor, c).contains(action)) throw conflict("INVALID_TRANSITION");
        return c;
    }

    private void requireRole(ActorPrincipal actor, ActorRole role) {
        if (actor.role() != role) throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Action unavailable.");
    }

    private DomainException invalid(String message) {
        return new DomainException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
    }

    private DomainException conflict(String code) {
        return new DomainException(HttpStatus.CONFLICT, code, "Check the latest case and evidence before continuing.");
    }
}
