package com.menix.backend.dto;

public record ApiErrorResponse(ErrorDetails error) {

    public static ApiErrorResponse of(
            String code,
            String message,
            boolean retryable,
            String requestId
    ) {
        return new ApiErrorResponse(new ErrorDetails(code, message, retryable, requestId));
    }

    public record ErrorDetails(String code, String message, boolean retryable, String requestId) {
    }

    public record FieldError(String field, String code, String message) {
    }
}
