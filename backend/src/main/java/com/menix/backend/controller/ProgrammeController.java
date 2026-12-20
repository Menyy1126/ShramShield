package com.menix.backend.controller;

import com.menix.backend.config.ActorPrincipalProvider;
import com.menix.backend.dto.ProgrammeListResponse;
import com.menix.backend.service.ImpactService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assistance-programmes")
public class ProgrammeController {
    private final ActorPrincipalProvider actors;
    private final ImpactService service;
    public ProgrammeController(ActorPrincipalProvider actors, ImpactService service) { this.actors = actors; this.service = service; }
    @GetMapping public ProgrammeListResponse list(@RequestParam(required = false) String periodId, HttpServletRequest request) {
        return service.programmes(actors.current(request), periodId);
    }
}
