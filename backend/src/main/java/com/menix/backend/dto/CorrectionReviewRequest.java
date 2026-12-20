package com.menix.backend.dto;

import com.menix.backend.enums.CorrectionDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CorrectionReviewRequest(@NotNull CorrectionDecision decision, @Positive int expectedCaseVersion,
                                      @NotBlank @Size(max = 500) String reason, String evidenceRef) { }
