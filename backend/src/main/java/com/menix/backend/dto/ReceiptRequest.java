package com.menix.backend.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record ReceiptRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{1,64}") String providerId,
                             @NotBlank @Size(max = 100) @Pattern(regexp = "[ A-Za-z0-9._/-]+") String providerReference,
                             @Positive @Max(9007199254740991L) long amountPaise,
                             @NotNull LocalDate receivedOn,
                             @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{1,100}") String evidenceRef) {}
