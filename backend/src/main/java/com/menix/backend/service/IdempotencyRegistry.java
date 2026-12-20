package com.menix.backend.service;

import com.menix.backend.exception.DomainException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Process-local demo retry registry. Durable conditional writes are required in a hosted adapter. */
@Component
public class IdempotencyRegistry {
    private final Map<String, Entry> entries = new HashMap<>();
    private final ThreadLocal<Boolean> replayed = ThreadLocal.withInitial(() -> false);

    @SuppressWarnings("unchecked")
    public synchronized <T> T execute(String actor, String operation, String key, String fingerprint, Supplier<T> write) {
        replayed.set(false);
        if (key == null || key.isBlank() || key.length() > 200) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "A valid Idempotency-Key is required.");
        }
        String scopedKey = actor + "\u0000" + operation + "\u0000" + key;
        Entry existing = entries.get(scopedKey);
        if (existing != null) {
            if (!existing.fingerprint.equals(fingerprint)) {
                throw new DomainException(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT",
                        "This Idempotency-Key was already used for a different request.");
            }
            replayed.set(true);
            return (T) existing.response;
        }
        T response = write.get();
        entries.put(scopedKey, new Entry(fingerprint, response));
        return response;
    }

    public boolean wasReplay() { return replayed.get(); }

    private record Entry(String fingerprint, Object response) { }
}
