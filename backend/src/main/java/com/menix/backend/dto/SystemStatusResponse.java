package com.menix.backend.dto;

public record SystemStatusResponse(
        String application,
        String team,
        String status,
        String version,
        String message
) {
}
