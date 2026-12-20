package com.menix.backend.controller;

import com.menix.backend.config.ActorPrincipalProvider;
import com.menix.backend.dto.CorrectionComparisonResponse;
import com.menix.backend.dto.CorrectionResponse;
import com.menix.backend.dto.CorrectionReviewRequest;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.service.CorrectionService;
import com.menix.backend.service.IdempotencyRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/corrections")
public class CorrectionController {
    private final ActorPrincipalProvider actors;
    private final CorrectionService service;
    private final IdempotencyRegistry idempotency;
    public CorrectionController(ActorPrincipalProvider actors, CorrectionService service, IdempotencyRegistry idempotency) {
        this.actors = actors; this.service = service; this.idempotency = idempotency;
    }
    @GetMapping("/{id}") public ResponseEntity<CorrectionResponse> get(@PathVariable String id, HttpServletRequest request) {
        CorrectionResponse result = service.get(actors.current(request), id);
        return ResponseEntity.ok().header("ETag", "\"correction-" + result.correctionVersion() + "\"").body(result);
    }
    @PatchMapping("/{id}/review")
    public ResponseEntity<CorrectionComparisonResponse> review(@PathVariable String id,
                                                               @Valid @RequestBody CorrectionReviewRequest body,
                                                               @RequestHeader(value = "If-Match", required = false) String ifMatch,
                                                               @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                                               HttpServletRequest request) {
        ActorPrincipal actor = actors.current(request);
        CorrectionComparisonResponse result = service.review(actor, id, body, ifMatch, key);
        return ResponseEntity.ok().header("ETag", "\"correction-" + result.correctionVersion() + "\"")
                .header("Idempotency-Replayed", Boolean.toString(idempotency.wasReplay())).body(result);
    }
}
