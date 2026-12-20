package com.menix.backend.model;

import com.menix.backend.enums.CorrectionStatus;

import java.time.Instant;
import java.util.List;

public record Correction(String correctionId, String caseId, String reporterId, String reviewerId,
                         CorrectionStatus status, int correctionVersion, int beforeRevision, Integer afterRevision,
                         int expectedCaseVersion, String reason, String reviewReason, Instant createdAt,
                         Instant reviewedAt, List<CorrectionChange> changes, String evidenceRef) {
    public Correction(String id, String caseId, String reporter, String reviewer, CorrectionStatus status,
                      int version, int before, Integer after, int expected, String reason, String reviewReason,
                      Instant created, Instant reviewed, List<CorrectionChange> changes) {
        this(id, caseId, reporter, reviewer, status, version, before, after, expected, reason, reviewReason,
                created, reviewed, changes, null);
    }
    public Correction {
        if (correctionId == null || correctionId.isBlank() || caseId == null || caseId.isBlank()
                || reporterId == null || reporterId.isBlank() || status == null || correctionVersion <= 0
                || beforeRevision <= 0 || expectedCaseVersion <= 0 || reason == null || reason.isBlank()
                || createdAt == null || changes == null || changes.isEmpty()) {
            throw new IllegalArgumentException("Correction identity, reason, versions and changes are required.");
        }
        changes = List.copyOf(changes);
    }

    public Correction decided(String actor, boolean verified, String reason, Instant at,
                              int updatedRevision, List<CorrectionChange> appliedChanges, String evidence) {
        return new Correction(correctionId, caseId, reporterId, actor,
                verified ? CorrectionStatus.VERIFIED : CorrectionStatus.REJECTED,
                Math.addExact(correctionVersion, 1), beforeRevision,
                verified ? updatedRevision : null, expectedCaseVersion, this.reason, reason, createdAt, at,
                verified ? appliedChanges : changes, evidence);
    }
}
