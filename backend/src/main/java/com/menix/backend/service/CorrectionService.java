package com.menix.backend.service;

import com.menix.backend.dto.CorrectionComparisonResponse;
import com.menix.backend.dto.CorrectionReportRequest;
import com.menix.backend.dto.CorrectionReportResponse;
import com.menix.backend.dto.CorrectionResponse;
import com.menix.backend.dto.CorrectionReviewRequest;
import com.menix.backend.engine.IncomeLossEngine;
import com.menix.backend.enums.ActorRole;
import com.menix.backend.enums.CorrectionChangeType;
import com.menix.backend.enums.CorrectionDecision;
import com.menix.backend.enums.CorrectionStatus;
import com.menix.backend.enums.PayStatus;
import com.menix.backend.exception.DomainException;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.model.AssistanceCase;
import com.menix.backend.model.AttendanceEvidence;
import com.menix.backend.model.CalculationRevision;
import com.menix.backend.model.Correction;
import com.menix.backend.model.CorrectionChange;
import com.menix.backend.model.ImpactAssessment;
import com.menix.backend.model.IncomeLossBreakdown;
import com.menix.backend.model.Shift;
import com.menix.backend.repository.ShramShieldRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class CorrectionService {
    private final ShramShieldRepository repository;
    private final ImpactService impactService;
    private final IncomeLossEngine incomeLossEngine;
    private final IdempotencyRegistry idempotency;

    public CorrectionService(ShramShieldRepository repository, ImpactService impactService, IncomeLossEngine incomeLossEngine,
                             IdempotencyRegistry idempotency) {
        this.repository = repository;
        this.impactService = impactService;
        this.incomeLossEngine = incomeLossEngine;
        this.idempotency = idempotency;
    }

    public CorrectionReportResponse report(ActorPrincipal actor, CorrectionReportRequest request,
                                           String ifMatch, String key) {
        requireRole(actor, ActorRole.WORKER);
        return idempotency.execute(actor.subjectId(), "POST:/api/v1/me/corrections", key,
                ifMatch + "\u0000" + request, () -> {
                    AssistanceCase current = repository.findCaseById(request.caseId()).orElseThrow(CorrectionService::notFound);
                    if (!current.workerId().equals(actor.workerId()) || !current.programId().equals(request.programId())
                            || !current.periodId().equals(request.periodId())) throw notFound();
                    requireEtag(ifMatch, "case", current.caseVersion());
                    if (current.pendingCorrectionId() != null) throw conflict("CORRECTION_PENDING", "A correction is already awaiting review.");
                    if (request.changes().stream().map(CorrectionReportRequest.Change::shiftId).distinct().count() != request.changes().size()) {
                        throw bad("DUPLICATE_SHIFT", "Each shift may appear only once in a correction.");
                    }
                    List<CorrectionChange> changes = new ArrayList<>();
                    for (CorrectionReportRequest.Change change : request.changes()) {
                        Shift shift = repository.findShift(actor.workerId(), change.shiftId()).orElseThrow(CorrectionService::notFound);
                        if (shift.evidenceVersion() != change.expectedEvidenceVersion()) throw conflict("EVIDENCE_CHANGED", "Shift evidence changed; reload before reporting.");
                        CorrectionReportRequest.Proposed proposed = change.proposed();
                        if (change.changeType() == CorrectionChangeType.PAYMENT_STATUS) {
                            if (proposed.payStatus() == null || proposed.retainedPayPaise() == null || proposed.retainedPayPaise() < 0
                                    || proposed.verifiedShiftPayPaise() != null || proposed.payStatus() == PayStatus.UNKNOWN) {
                                throw bad("INVALID_CORRECTION", "Payment corrections require payStatus and nonnegative retainedPayPaise.");
                            }
                            changes.add(new CorrectionChange(change.shiftId(), change.expectedEvidenceVersion(), change.changeType(),
                                    proposed.payStatus(), proposed.retainedPayPaise(), null, null, null, null, null));
                        } else {
                            if (proposed.verifiedShiftPayPaise() == null || proposed.verifiedShiftPayPaise() <= 0
                                    || proposed.payStatus() != null || proposed.retainedPayPaise() != null) {
                                throw bad("INVALID_CORRECTION", "Wage corrections require positive verifiedShiftPayPaise.");
                            }
                            if (shift.wageAllocations().size() != 1
                                    || !shift.wageAllocations().getFirst().interval().equals(shift.scheduledInterval())) {
                                throw bad("WAGE_ALLOCATION_REQUIRES_REVIEW",
                                        "A correction for a segmented wage schedule requires manual wage allocation review.");
                            }
                            changes.add(new CorrectionChange(change.shiftId(), change.expectedEvidenceVersion(), change.changeType(),
                                    null, null, proposed.verifiedShiftPayPaise(), null, null, null, null));
                        }
                    }
                    String correctionId = repository.nextCorrectionId();
                    AssistanceCase updatedCase = current.withCorrectionPending(correctionId);
                    Correction correction = new Correction(correctionId, current.caseId(), actor.subjectId(), null,
                            CorrectionStatus.PENDING, 1, current.calculationRevision(), null, updatedCase.caseVersion(),
                            request.reason().trim(), null, Instant.now(), null, changes);
                    repository.saveCorrectionProposal(updatedCase, correction);
                    return new CorrectionReportResponse(correctionId, current.caseId(), correction.status(),
                            correction.correctionVersion(), updatedCase.caseVersion());
                });
    }

    public CorrectionResponse get(ActorPrincipal actor, String correctionId) {
        Correction correction = repository.findCorrection(correctionId).orElseThrow(CorrectionService::notFound);
        AssistanceCase assistanceCase = repository.findCaseById(correction.caseId()).orElseThrow(CorrectionService::notFound);
        if (actor.role() == ActorRole.WORKER && !assistanceCase.workerId().equals(actor.workerId())) throw notFound();
        if (actor.role() == ActorRole.COORDINATOR) {
            boolean assigned = repository.findWorker(assistanceCase.workerId())
                    .map(worker -> worker.siteId().equals(actor.siteId())).orElse(false);
            if (!assigned) throw notFound();
        } else if (actor.role() != ActorRole.WORKER) {
            throw notFound();
        }
        return correctionResponse(correction, assistanceCase.caseVersion());
    }

    public CorrectionComparisonResponse review(ActorPrincipal actor, String correctionId,
                                               CorrectionReviewRequest request, String ifMatch, String key) {
        requireRole(actor, ActorRole.COORDINATOR);
        return idempotency.execute(actor.subjectId(), "PATCH:/api/v1/corrections/" + correctionId + "/review",
                key, ifMatch + "\u0000" + request, () -> {
                    Correction correction = repository.findCorrection(correctionId).orElseThrow(CorrectionService::notFound);
                    requireEtag(ifMatch, "correction", correction.correctionVersion());
                    if (correction.status() != CorrectionStatus.PENDING) throw conflict("CORRECTION_ALREADY_REVIEWED", "This correction has already been decided.");
                    if (correction.reporterId().equals(actor.subjectId())) throw new DomainException(HttpStatus.FORBIDDEN,
                            "INDEPENDENT_REVIEW_REQUIRED", "The correction reporter cannot review the same correction.");
                    AssistanceCase current = repository.findCaseById(correction.caseId()).orElseThrow(CorrectionService::notFound);
                    boolean assigned = repository.findWorker(current.workerId())
                            .map(worker -> worker.siteId().equals(actor.siteId())).orElse(false);
                    if (!assigned) throw notFound();
                    if (current.caseVersion() != request.expectedCaseVersion() || current.caseVersion() != correction.expectedCaseVersion()
                            || !correction.correctionId().equals(current.pendingCorrectionId())) {
                        throw conflict("STALE_VERSION", "The case changed. Reload the latest details before deciding.");
                    }
                    if (request.decision() == CorrectionDecision.VERIFY && (request.evidenceRef() == null || request.evidenceRef().isBlank())) {
                        throw bad("EVIDENCE_REQUIRED", "A verified correction requires an evidence reference.");
                    }
                    long previousLoss = current.estimatedLossPaise() == null ? 0 : current.estimatedLossPaise();
                    long previousGap = current.remainingGapPaise() == null ? 0 : current.remainingGapPaise();
                    if (request.decision() == CorrectionDecision.REJECT) {
                        AssistanceCase updatedCase = current.afterCorrection(current.estimatedLossPaise(), current.calculationRevision());
                        Correction rejected = correction.decided(actor.subjectId(), false, request.reason().trim(), Instant.now(),
                                current.calculationRevision(), correction.changes());
                        repository.commitCorrection(List.of(), null, updatedCase, rejected);
                        return new CorrectionComparisonResponse(rejected.correctionId(), rejected.caseId(), rejected.status(),
                                current.estimatedLossPaise(), current.estimatedLossPaise(), previousGap, updatedCase.remainingGapPaise(),
                                List.of(), 0, updatedCase.calculationRevision(), updatedCase.caseVersion(), rejected.correctionVersion(),
                                "The correction was rejected; the verified calculation and receipts were retained.");
                    }

                    List<Shift> updatedShifts = new ArrayList<>();
                    List<CorrectionChange> appliedChanges = new ArrayList<>();
                    for (CorrectionChange change : correction.changes()) {
                        Shift oldShift = repository.findShift(current.workerId(), change.shiftId()).orElseThrow(CorrectionService::notFound);
                        if (oldShift.evidenceVersion() != change.expectedEvidenceVersion()) throw conflict("EVIDENCE_CHANGED", "Shift evidence changed; no correction was applied.");
                        Shift updated = change.changeType() == CorrectionChangeType.PAYMENT_STATUS
                                ? oldShift.withAttendance(oldShift.attendance().withPayment(change.proposedPayStatus(), change.proposedRetainedPayPaise()))
                                : oldShift.withVerifiedShiftPay(change.proposedScheduledPayPaise());
                        updatedShifts.add(updated);
                        appliedChanges.add(change.verified(oldShift, updated));
                    }
                    CalculationRevision previousRevision = repository.findCalculationRevisions(current.caseId()).stream()
                            .filter(item -> item.revision() == current.calculationRevision()).findFirst()
                            .orElseThrow(() -> conflict("CALCULATION_HISTORY_MISSING", "The current calculation revision is unavailable."));
                    Map<String, IncomeLossBreakdown> mergedLines = new TreeMap<>();
                    previousRevision.breakdowns().forEach(line -> mergedLines.put(line.shiftId(), line));
                    if (mergedLines.size() != repository.findShifts(current.workerId(), current.periodId()).size()) {
                        throw conflict("CALCULATION_HISTORY_INCOMPLETE", "The current calculation does not contain a complete shift snapshot.");
                    }
                    for (Shift updated : updatedShifts) mergedLines.put(updated.shiftId(), impactService.assessShift(updated, current.periodId()));
                    List<IncomeLossBreakdown> lines = List.copyOf(mergedLines.values());
                    int newRevision = Math.addExact(current.calculationRevision(), 1);
                    ImpactAssessment recalculated = incomeLossEngine.assessImpact(current.workerId(),
                            current.programId(), current.periodId(), current.caseId(), newRevision, lines, current.receipts(), Instant.now());
                    if (recalculated.estimatedLossPaise() == null) throw conflict("RECALCULATION_PENDING", "The correction leaves evidence pending and cannot be approved yet.");
                    AssistanceCase updatedCase = current.afterCorrection(recalculated.estimatedLossPaise(), newRevision);
                    Correction verified = correction.decided(actor.subjectId(), true, request.reason().trim(), Instant.now(), newRevision, appliedChanges);
                    CalculationRevision revisedSnapshot = new CalculationRevision(current.caseId(), newRevision,
                            recalculated.affectedShifts(), recalculated.pendingShifts(), recalculated.estimatedLossPaise(),
                            recalculated.confirmedSupportPaise(), recalculated.remainingGapPaise(), Instant.now(),
                            "Income was recalculated after verified correction.", recalculated.breakdowns());
                    repository.commitCorrection(updatedShifts, revisedSnapshot, updatedCase, verified);
                    long difference = Math.subtractExact(previousLoss, recalculated.estimatedLossPaise());
                    return new CorrectionComparisonResponse(verified.correctionId(), verified.caseId(), verified.status(),
                            current.estimatedLossPaise(), updatedCase.estimatedLossPaise(), previousGap, updatedCase.remainingGapPaise(),
                            appliedChanges.stream().map(CorrectionChange::shiftId).toList(), difference,
                            updatedCase.calculationRevision(), updatedCase.caseVersion(), verified.correctionVersion(),
                            "Income was recalculated from the reviewed payment evidence; confirmed receipts remain unchanged.");
                });
    }

    private CorrectionResponse correctionResponse(Correction correction, int caseVersion) {
        return new CorrectionResponse(correction.correctionId(), correction.caseId(), correction.status(),
                correction.correctionVersion(), correction.beforeRevision(), correction.afterRevision(), correction.reason(),
                correction.changes().stream().map(change -> new CorrectionResponse.Change(change.shiftId(), change.oldEvidenceVersion(),
                        change.newEvidenceVersion(), change.oldPayStatus(), change.newPayStatus())).toList(), correction.reviewReason(), caseVersion);
    }
    private static void requireRole(ActorPrincipal actor, ActorRole role) {
        if (actor.role() != role) throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN", "This action is not available to this role.");
    }
    private static void requireEtag(String etag, String type, int version) {
        if (etag == null || etag.isBlank()) throw bad("IF_MATCH_REQUIRED", "If-Match is required for this update.");
        if (!etag.equals("\"" + type + "-" + version + "\"")) throw conflict("STALE_VERSION", "The resource changed. Reload the latest version before updating.");
    }
    private static DomainException bad(String code, String message) { return new DomainException(HttpStatus.BAD_REQUEST, code, message); }
    private static DomainException conflict(String code, String message) { return new DomainException(HttpStatus.CONFLICT, code, message); }
    private static DomainException notFound() { return new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "The requested resource was not found."); }
}
