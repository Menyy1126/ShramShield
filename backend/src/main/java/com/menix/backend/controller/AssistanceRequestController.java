package com.menix.backend.controller;

import com.menix.backend.config.ActorPrincipalProvider;
import com.menix.backend.dto.AssistanceRequestRequest;
import com.menix.backend.dto.AssistanceRequestResponse;
import com.menix.backend.service.IdempotencyRegistry;
import com.menix.backend.service.AssistanceRequestService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assistance-requests")
public class AssistanceRequestController {
    private final ActorPrincipalProvider actors;
    private final AssistanceRequestService service;
    private final IdempotencyRegistry idempotency;
    public AssistanceRequestController(ActorPrincipalProvider actors, AssistanceRequestService service,
                                       IdempotencyRegistry idempotency) {
        this.actors = actors;
        this.service = service;
        this.idempotency = idempotency;
    }
    @PostMapping
    public ResponseEntity<AssistanceRequestResponse> submit(@Valid @RequestBody AssistanceRequestRequest body,
                                                             @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                                             HttpServletRequest request) {
        AssistanceRequestResponse result = service.submit(actors.current(request), body, key);
        boolean replayed = idempotency.wasReplay();
        return ResponseEntity.status(!replayed && "CREATED".equals(result.resolution()) ? HttpStatus.CREATED : HttpStatus.OK)
                .eTag("\"case-" + result.caseVersion() + "\"")
                .header("Idempotency-Replayed", Boolean.toString(replayed)).body(result);
    }
}
