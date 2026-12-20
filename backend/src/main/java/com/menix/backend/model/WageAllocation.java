package com.menix.backend.model;

public record WageAllocation(TimeInterval interval, long scheduledPayPaise) {
    public WageAllocation {
        if (interval == null || scheduledPayPaise <= 0) {
            throw new IllegalArgumentException("A wage allocation needs an interval and positive integer paise.");
        }
    }
}
