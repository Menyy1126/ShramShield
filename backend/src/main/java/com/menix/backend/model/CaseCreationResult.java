package com.menix.backend.model;

public record CaseCreationResult(AssistanceCase assistanceCase, boolean created) {
    public CaseCreationResult {
        if (assistanceCase == null) throw new IllegalArgumentException("A case creation result requires a case.");
    }
}
