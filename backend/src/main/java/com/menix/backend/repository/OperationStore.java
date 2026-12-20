package com.menix.backend.repository;

import com.menix.backend.model.ActorPrincipal;
import java.util.function.Supplier;

public interface OperationStore {
    record Result<T>(T value, boolean replayed) {}
    <T> Result<T> execute(ActorPrincipal actor, String keyHash, String fingerprint,
                          Class<T> responseType, Supplier<T> operation);
}
