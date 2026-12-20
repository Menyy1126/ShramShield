package com.menix.backend.controller;

import com.menix.backend.config.ActorPrincipalProvider;
import com.menix.backend.dto.RestrictionListResponse;
import com.menix.backend.service.ImpactService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/restrictions")
public class RestrictionController {
    private final ActorPrincipalProvider actors;
    private final ImpactService service;
    public RestrictionController(ActorPrincipalProvider actors, ImpactService service) { this.actors = actors; this.service = service; }
    @GetMapping public RestrictionListResponse list(@RequestParam String siteId, @RequestParam String periodId,
                                                    HttpServletRequest request) {
        return service.restrictions(actors.current(request), siteId, periodId);
    }
}
