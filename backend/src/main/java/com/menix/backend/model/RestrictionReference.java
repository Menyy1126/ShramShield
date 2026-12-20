package com.menix.backend.model;

public record RestrictionReference(String orderId, int revision, String sourceRef) {
    public RestrictionReference {
        if (orderId == null || orderId.isBlank() || sourceRef == null || sourceRef.isBlank() || revision <= 0) {
            throw new IllegalArgumentException("Restriction references require an order, revision and source.");
        }
    }
}
