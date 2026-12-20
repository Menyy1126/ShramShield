package com.menix.backend.dto;

import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import com.menix.backend.exception.DomainException;
import org.springframework.http.HttpStatus;

public record CasePage<T>(List<T> items, String nextCursor) {
    public static <T> CasePage<T> of(List<T> rows, int limit, String cursor, String scope) {
        if (limit < 1 || limit > 50) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "limit must be between 1 and 50.");
        }
        int start = 0;
        if (cursor != null) {
            try {
                String val = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
                if (!val.startsWith(scope + "#")) throw new IllegalArgumentException();
                start = Integer.parseInt(val.substring(scope.length() + 1));
                if (start < 0 || start > rows.size()) throw new IllegalArgumentException();
            } catch (IllegalArgumentException ex) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_CURSOR", "The page cursor is invalid.");
            }
        }
        try {
            int end = Math.min(rows.size(), Math.addExact(start, limit));
            String next = end == rows.size() ? null : Base64.getUrlEncoder().withoutPadding()
                    .encodeToString((scope + "#" + end).getBytes(StandardCharsets.UTF_8));
            return new CasePage<>(rows.subList(start, end), next);
        } catch (ArithmeticException ex) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "The page size is invalid.");
        }
    }
}
