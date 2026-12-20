package com.menix.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record WorkerProfileCreateRequest(@NotBlank @Size(max = 100) String displayName,
                                         @NotBlank @Size(max = 80) String occupation,
                                         @NotEmpty @Size(max = 20) Set<@NotBlank @Size(max = 40) String> skillCodes,
                                         @Positive long dailyWagePaise,
                                         @NotBlank String preferredLanguage) { }
