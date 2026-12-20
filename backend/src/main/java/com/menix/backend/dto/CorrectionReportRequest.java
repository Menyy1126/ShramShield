package com.menix.backend.dto;

import com.menix.backend.enums.CorrectionChangeType;
import com.menix.backend.enums.PayStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CorrectionReportRequest(@NotBlank String caseId, @NotBlank String programId,
                                      @NotBlank String periodId, @NotBlank @Size(max = 500) String reason,
                                      @NotEmpty @Size(max = 15) List<@Valid Change> changes) {
    public record Change(@NotBlank String shiftId, @Positive int expectedEvidenceVersion,
                         @NotNull CorrectionChangeType changeType, @NotNull @Valid Proposed proposed) { }
    public record Proposed(PayStatus payStatus, Long retainedPayPaise, Long verifiedShiftPayPaise) { }
}
