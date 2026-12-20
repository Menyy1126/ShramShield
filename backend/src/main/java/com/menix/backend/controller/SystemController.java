package com.menix.backend.controller;

import com.menix.backend.dto.SystemStatusResponse;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    private final BuildProperties buildProperties;

    public SystemController(BuildProperties buildProperties) {
        this.buildProperties = buildProperties;
    }

    @GetMapping("/status")
    public SystemStatusResponse getSystemStatus() {
        return new SystemStatusResponse(
                "ShramShield",
                "Menix",
                "RUNNING",
                buildProperties.getVersion(),
                "ShramShield API is running successfully"
        );
    }
}
