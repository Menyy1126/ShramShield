package com.menix.backend.model;

import com.menix.backend.enums.ActorRole;

public record ActorPrincipal(String subjectId, ActorRole role, String workerId, String siteId,
                             String actorId, String orgId, java.util.Set<String> programIds, int bindingVersion) {
    public ActorPrincipal(String subjectId, ActorRole role, String workerId, String siteId) {
        this(subjectId, role, workerId, siteId, workerId != null ? workerId :
                subjectId.replace("demo-coordinator-", ""), "O1", java.util.Set.of("P001"), 1);
    }

    public boolean permits(AssistanceCase item) {
        if (!programIds.contains(item.programId()) || !item.siteId().equals(siteId)) return false;
        return role == ActorRole.WORKER && item.workerId().equals(workerId)
                || role == ActorRole.COORDINATOR && item.reviewerId().equals(actorId) && item.orgId().equals(orgId);
    }
    public ActorPrincipal {
        programIds = java.util.Set.copyOf(programIds);
        if (subjectId == null || subjectId.isBlank() || role == null) {
            throw new IllegalArgumentException("A principal needs a subject and role.");
        }
    }
}
