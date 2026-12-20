package com.menix.backend.controller;

import com.menix.backend.config.ActorPrincipalProvider;
import com.menix.backend.dto.*;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.service.CorrectionService;
import com.menix.backend.service.ImpactService;
import com.menix.backend.service.IdempotencyRegistry;
import com.menix.backend.service.WorkerProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class WorkerController {
    private final ActorPrincipalProvider actors;
    private final WorkerProfileService profiles;
    private final ImpactService impacts;
    private final CorrectionService corrections;
    private final IdempotencyRegistry idempotency;

    public WorkerController(ActorPrincipalProvider actors, WorkerProfileService profiles, ImpactService impacts,
                            CorrectionService corrections, IdempotencyRegistry idempotency) {
        this.actors = actors;
        this.profiles = profiles;
        this.impacts = impacts;
        this.corrections = corrections;
        this.idempotency = idempotency;
    }

    @GetMapping("/me")
    public ResponseEntity<WorkerProfileResponse> profile(HttpServletRequest request) {
        WorkerProfileResponse result = profiles.profile(actor(request));
        return ResponseEntity.ok().header("ETag", "\"profile-" + result.profileVersion() + "\"").body(result);
    }

    @PostMapping("/me")
    public ResponseEntity<WorkerProfileResponse> register(@Valid @RequestBody WorkerProfileCreateRequest body,
                                                           @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                                           HttpServletRequest request) {
        WorkerProfileResponse result = profiles.register(actor(request), body, key);
        boolean replayed = idempotency.wasReplay();
        return ResponseEntity.status(replayed ? HttpStatus.OK : HttpStatus.CREATED).header("ETag", "\"profile-" + result.profileVersion() + "\"")
                .header("Idempotency-Replayed", Boolean.toString(idempotency.wasReplay())).body(result);
    }

    @PatchMapping("/me")
    public ResponseEntity<WorkerProfileResponse> update(@Valid @RequestBody WorkerProfileUpdateRequest body,
                                                         @RequestHeader(value = "If-Match", required = false) String ifMatch,
                                                         @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                                         HttpServletRequest request) {
        WorkerProfileResponse result = profiles.update(actor(request), body, ifMatch, key);
        return ResponseEntity.ok().header("ETag", "\"profile-" + result.profileVersion() + "\"")
                .header("Idempotency-Replayed", Boolean.toString(idempotency.wasReplay())).body(result);
    }

    @GetMapping("/me/impact")
    public ImpactResponse impact(@RequestParam String programId, @RequestParam String periodId,
                                 HttpServletRequest request) {
        return impacts.impact(actor(request), programId, periodId);
    }

    @GetMapping("/me/shifts")
    public ShiftListResponse shifts(@RequestParam String programId, @RequestParam String periodId,
                                    @RequestParam(defaultValue = "ALL") String status,
                                    @RequestParam(defaultValue = "20") int limit,
                                    @RequestParam(required = false) String cursor, HttpServletRequest request) {
        ActorPrincipal actor = actor(request);
        return impacts.shifts(actor, programId, periodId, status, limit, cursor);
    }

    @PostMapping("/me/corrections")
    public ResponseEntity<CorrectionReportResponse> reportCorrection(@Valid @RequestBody CorrectionReportRequest body,
                                                                      @RequestHeader(value = "If-Match", required = false) String ifMatch,
                                                                      @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                                                      HttpServletRequest request) {
        CorrectionReportResponse result = corrections.report(actor(request), body, ifMatch, key);
        boolean replayed = idempotency.wasReplay();
        return ResponseEntity.status(replayed ? HttpStatus.OK : HttpStatus.CREATED)
                .header("ETag", "\"correction-" + result.correctionVersion() + "\"")
                .header("Idempotency-Replayed", Boolean.toString(replayed)).body(result);
    }

    private ActorPrincipal actor(HttpServletRequest request) { return actors.current(request); }
}
