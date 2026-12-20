package com.menix.backend.model;

import java.util.Comparator;
import java.util.List;

public record Restriction(String orderId, List<RestrictionRevision> revisions) {
    public Restriction {
        if (orderId == null || orderId.isBlank() || revisions == null || revisions.isEmpty()) {
            throw new IllegalArgumentException("A restriction requires an ID and at least one revision.");
        }
        revisions = revisions.stream().sorted(Comparator.comparingInt(RestrictionRevision::revision)).toList();
        if (revisions.stream().anyMatch(revision -> !orderId.equals(revision.orderId()))) {
            throw new IllegalArgumentException("Restriction revisions must have the parent order ID.");
        }
        if (revisions.stream().map(RestrictionRevision::revision).distinct().count() != revisions.size()) {
            throw new IllegalArgumentException("Restriction revision numbers must be unique.");
        }
    }
}
