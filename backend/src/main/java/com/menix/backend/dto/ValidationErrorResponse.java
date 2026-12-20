package com.menix.backend.dto;

import java.util.List;

public record ValidationErrorResponse(ErrorDetails error) {

    public static ValidationErrorResponse of(
            String message,
            String requestId,
            List<ApiErrorResponse.FieldError> fieldErrors
    ) {
        return new ValidationErrorResponse(new ErrorDetails(
                "VALIDATION_FAILED",
                message,
                false,
                requestId,
                List.copyOf(fieldErrors)
        ));
    }

    public record ErrorDetails(
            String code,
            String message,
            boolean retryable,
            String requestId,
            List<ApiErrorResponse.FieldError> fieldErrors
    ) {
    }
}
