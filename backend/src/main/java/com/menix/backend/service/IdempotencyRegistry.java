package com.menix.backend.service;

import com.menix.backend.exception.DomainException;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.repository.OperationStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.function.Supplier;

@Component
public class IdempotencyRegistry {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final Map<String, Entry> entries = new HashMap<>();
    private final ThreadLocal<Boolean> replayed = ThreadLocal.withInitial(() -> false);
    private final OperationStore durable;

    public IdempotencyRegistry() { durable = null; }

    @Autowired
    public IdempotencyRegistry(Optional<OperationStore> store) { durable = store.orElse(null); }

    public <T> T execute(ActorPrincipal actor, String route, String key, String etag, Object body,
                         Class<T> type, Supplier<T> write) {
        replayed.set(false);
        if (key == null || key.isBlank() || key.length() > 200) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "A valid Idempotency-Key is required.");
        }
        String fingerprint = hash(Arrays.asList(actor, route, etag, body));
        var result = durable == null ? local(actor.subjectId() + ":" + hash(key), fingerprint, type, write)
                : durable.execute(actor, hash(key), fingerprint, type, write);
        replayed.set(result.replayed());
        return result.value();
    }

    private static String hash(Object input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(JSON.writeValueAsBytes(input)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private synchronized <T> OperationStore.Result<T> local(String key, String fingerprint, Class<T> type, Supplier<T> write) {
        Entry existing = entries.get(key);
        if (existing != null) {
            if (!existing.fingerprint.equals(fingerprint)) throw new DomainException(HttpStatus.CONFLICT,
                    "IDEMPOTENCY_CONFLICT", "This key was already used for a different request.");
            return new OperationStore.Result<>(type.cast(existing.response), true);
        }
        T response = write.get();
        entries.put(key, new Entry(fingerprint, response));
        return new OperationStore.Result<>(response, false);
    }

    public boolean wasReplay() { return replayed.get(); }
    private record Entry(String fingerprint, Object response) {}
}
