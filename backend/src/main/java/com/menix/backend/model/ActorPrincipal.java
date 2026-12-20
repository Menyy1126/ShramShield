package com.menix.backend.model;

import com.menix.backend.enums.ActorRole;

public record ActorPrincipal(String subjectId, ActorRole role, String workerId, String siteId) {
    public ActorPrincipal {
        if (subjectId == null || subjectId.isBlank() || role == null) {
            throw new IllegalArgumentException("A principal needs a subject and role.");
        }
    }
}
