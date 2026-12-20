package com.menix.backend.dto;

import jakarta.validation.constraints.Size;

import java.util.Set;

public record WorkerProfileUpdateRequest(String preferredLanguage,
                                         @Size(max = 20) Set<@Size(max = 40) String> skillCodes) { }
