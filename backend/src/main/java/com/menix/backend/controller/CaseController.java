package com.menix.backend.controller;

import com.menix.backend.config.ActorPrincipalProvider;
import com.menix.backend.dto.*;
import com.menix.backend.enums.AssistanceStatus;
import com.menix.backend.model.CaseEvent;
import com.menix.backend.service.CaseService;
import com.menix.backend.service.IdempotencyRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class CaseController {
    private final ActorPrincipalProvider actors;
    private final CaseService service;
    private final IdempotencyRegistry operations;

    public CaseController(ActorPrincipalProvider actors, CaseService service, IdempotencyRegistry operations) {
        this.actors = actors;
        this.service = service;
        this.operations = operations;
    }

    @GetMapping("/assistance-requests/{id}")
    public ResponseEntity<CaseDetail> get(@PathVariable String id, HttpServletRequest req) {
        var item = service.get(actors.current(req), id);
        return ResponseEntity.ok().eTag("case-" + item.caseVersion()).body(item);
    }

    @GetMapping("/assistance-requests/{id}/history")
    public CasePage<CaseEvent> history(@PathVariable String id, @RequestParam(defaultValue="20") int limit,
                                       @RequestParam(required=false) String cursor, HttpServletRequest req) {
        return service.history(actors.current(req), id, limit, cursor);
    }

    @GetMapping("/me/assistance-requests")
    public CasePage<WorkerCaseSummary> mine(@RequestParam(required=false) String programId,
            @RequestParam(required=false) String periodId, @RequestParam(required=false) AssistanceStatus status,
            @RequestParam(defaultValue="20") int limit, @RequestParam(required=false) String cursor, HttpServletRequest req) {
        return service.mine(actors.current(req), programId, periodId, status, limit, cursor);
    }

    @GetMapping("/reviewer/requests")
    public CasePage<ReviewerCaseSummary> queue(@RequestParam String periodId,
            @RequestParam(required=false) AssistanceStatus status, @RequestParam(defaultValue="20") int limit,
            @RequestParam(required=false) String cursor, HttpServletRequest req) {
        return service.queue(actors.current(req), periodId, status, limit, cursor);
    }

    @PatchMapping("/assistance-requests/{id}/review")
    public ResponseEntity<CaseDetail> review(@PathVariable String id, @Valid @RequestBody CaseReviewRequest body,
                                             HttpServletRequest req) {
        return result(service.review(actors.current(req), id, body,
                req.getHeader("If-Match"), req.getHeader("Idempotency-Key")), 200);
    }

    @PostMapping("/assistance-requests/{id}/receipts")
    public ResponseEntity<CaseDetail> receipt(@PathVariable String id, @Valid @RequestBody ReceiptRequest body,
                                              HttpServletRequest req) {
        return result(service.receive(actors.current(req), id, body,
                req.getHeader("If-Match"), req.getHeader("Idempotency-Key")), 201);
    }

    private ResponseEntity<CaseDetail> result(CaseDetail detail, int status) {
        boolean replayed = operations.wasReplay();
        return ResponseEntity.status(replayed ? 200 : status).eTag("case-" + detail.caseVersion())
                .header("Idempotency-Replayed", Boolean.toString(replayed)).body(detail);
    }
}
