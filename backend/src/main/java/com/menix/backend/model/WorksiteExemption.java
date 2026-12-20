package com.menix.backend.model;

public record WorksiteExemption(
        String orderId,
        int revision,
        String clause,
        String evidenceRef,
        boolean verified
) {
    public WorksiteExemption {
        if (orderId == null || orderId.isBlank() || clause == null || clause.isBlank()
                || evidenceRef == null || evidenceRef.isBlank() || revision <= 0) {
            throw new IllegalArgumentException("Exemption order, revision, clause and evidence are required.");
        }
    }
}
