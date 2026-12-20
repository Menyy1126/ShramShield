package com.menix.backend.model;

import com.menix.backend.enums.RestrictionClassification;

import java.util.List;

public record RestrictionAssessment(
        RestrictionClassification classification,
        List<TimeInterval> affectedIntervals,
        int affectedMinutes,
        List<RestrictionReference> applicableOrders,
        String reasonCode,
        String explanation
) {
    public RestrictionAssessment {
        if (classification == null || affectedMinutes < 0 || reasonCode == null || explanation == null) {
            throw new IllegalArgumentException("Restriction assessment fields are required.");
        }
        affectedIntervals = List.copyOf(affectedIntervals);
        applicableOrders = List.copyOf(applicableOrders);
    }
}
