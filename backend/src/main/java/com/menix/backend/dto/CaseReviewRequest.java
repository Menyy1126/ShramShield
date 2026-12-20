package com.menix.backend.dto;

import jakarta.validation.constraints.*;

public record CaseReviewRequest(@NotBlank @Size(max = 32) String action,
                                @NotBlank @Size(max = 500) String reason,
                                @Pattern(regexp = "[a-zA-Z0-9._-]{1,100}") String evidenceRef) {}
