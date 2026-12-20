package com.menix.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record AssistanceRequestRequest(@NotBlank String programId, @NotBlank String periodId,
                                       @Positive int calculationRevision) { }
