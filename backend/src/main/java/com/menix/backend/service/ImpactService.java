package com.menix.backend.service;

import com.menix.backend.dto.ImpactResponse;
import com.menix.backend.dto.ProgrammeListResponse;
import com.menix.backend.dto.RestrictionListResponse;
import com.menix.backend.dto.ShiftListResponse;
import com.menix.backend.dto.ShiftResponse;
import com.menix.backend.engine.IncomeLossEngine;
import com.menix.backend.engine.RestrictionEngine;
import com.menix.backend.enums.ActorRole;
import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.PayStatus;
import com.menix.backend.exception.DomainException;
import com.menix.backend.model.*;
import com.menix.backend.repository.ShramShieldRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class ImpactService {
    private final ShramShieldRepository repository;
    private final RestrictionEngine restrictionEngine;
    private final IncomeLossEngine incomeLossEngine;

    public ImpactService(ShramShieldRepository repository, RestrictionEngine restrictionEngine,
                         IncomeLossEngine incomeLossEngine) {
        this.repository = repository;
        this.restrictionEngine = restrictionEngine;
        this.incomeLossEngine = incomeLossEngine;
    }

    public ImpactResponse impact(ActorPrincipal actor, String programId, String periodId) {
        requireWorker(actor);
        Worker worker = worker(actor.workerId());
        AssistanceProgramme programme = programme(programId, periodId);
        AssistanceCase assistanceCase = repository.findCase(worker.workerId(), programId, periodId).orElse(null);
        List<IncomeLossBreakdown> lines = assessShifts(worker, periodId);
        List<AssistanceReceipt> receipts = assistanceCase == null ? List.of() : assistanceCase.receipts();
        ImpactAssessment computed = incomeLossEngine.assessImpact(worker.workerId(), programId, periodId,
                assistanceCase == null ? null : assistanceCase.caseId(),
                assistanceCase == null ? 1 : assistanceCase.calculationRevision(), lines, receipts, Instant.now());
        Long loss = computed.estimatedLossPaise();
        Long gap = computed.remainingGapPaise();
        int revision = computed.calculationRevision();
        if (assistanceCase != null) {
            loss = assistanceCase.estimatedLossPaise();
            gap = assistanceCase.remainingGapPaise();
            revision = assistanceCase.calculationRevision();
        }
        boolean canRequest = assistanceCase == null && programme.openAt(Instant.now())
                && computed.pendingShifts() == 0 && loss != null && loss > 0;
        return new ImpactResponse(worker.workerId(), programId, periodId,
                assistanceCase == null ? null : assistanceCase.caseId(), revision,
                computed.restrictionAffectedShifts(), computed.restrictionAffectedShifts(),
                computed.verifiedUnpaidShifts(),
                computed.pendingShifts(), loss, computed.confirmedSupportPaise(), gap, "INR", canRequest, Instant.now());
    }

    public ShiftListResponse shifts(ActorPrincipal actor, String programId, String periodId,
                                    String status, int limit, String cursor) {
        requireWorker(actor);
        worker(actor.workerId());
        programme(programId, periodId);
        if (limit < 1 || limit > 50) throw bad("INVALID_LIMIT", "limit must be between 1 and 50.");
        if (!Set.of("ALL", "AFFECTED", "PAID", "EXEMPT", "UNAFFECTED", "PENDING_REVIEW").contains(status)) {
            throw bad("INVALID_STATUS_FILTER", "status is not a supported shift filter.");
        }
        List<ShiftResponse> response = new ArrayList<>();
        for (Shift shift : repository.findShifts(actor.workerId(), periodId)) {
            RestrictionAssessment restriction = restrictionFor(shift, periodId);
            IncomeLossBreakdown loss = incomeLossEngine.assess(shift, restriction);
            String classification = restriction.classification().name();
            if ("PAID".equals(status) && shift.attendance().payStatus() != PayStatus.PAID) continue;
            if ("AFFECTED".equals(status) && !"AFFECTED".equals(classification)) continue;
            if ("EXEMPT".equals(status) && !"EXEMPT".equals(classification)) continue;
            if ("UNAFFECTED".equals(status) && !"UNAFFECTED".equals(classification)) continue;
            if ("PENDING_REVIEW".equals(status) && loss.lossPaise() != null) continue;
            response.add(new ShiftResponse(shift.shiftId(), shift.siteId(), shift.workDate(),
                    shift.scheduledInterval().start(), shift.scheduledInterval().end(), shift.scheduledWorkingMinutes(), restriction.affectedMinutes(), loss.expectedCancelledPayPaise(),
                    classification, loss.lossPaise() == null ? EvidenceStatus.PENDING_REVIEW : EvidenceStatus.VERIFIED,
                    shift.attendance().payStatus(),
                    shift.evidenceVersion(), restriction.applicableOrders(), loss.lossPaise(), loss.reasonCode()));
        }
        int offset = parseShiftCursor(cursor, actor.workerId(), programId, periodId, status);
        if (offset > response.size()) throw bad("INVALID_CURSOR", "The shift cursor is invalid or expired.");
        int end = Math.min(response.size(), offset + limit);
        String next = end < response.size() ? shiftCursor(actor.workerId(), programId, periodId, status, end) : null;
        return new ShiftListResponse(response.subList(offset, end), next, calculationRevision(actor, programId, periodId));
    }

    public int calculationRevision(ActorPrincipal actor, String programId, String periodId) {
        requireWorker(actor);
        programme(programId, periodId);
        return repository.findCase(actor.workerId(), programId, periodId)
                .map(AssistanceCase::calculationRevision).orElse(1);
    }

    public ProgrammeListResponse programmes(ActorPrincipal actor, String periodId) {
        requireWorker(actor);
        worker(actor.workerId());
        List<ProgrammeListResponse.Item> items = repository.findProgrammes(periodId).stream().map(programme ->
                new ProgrammeListResponse.Item(programme.programId(), programme.name(), programme.periodId(),
                        programme.periodLabel(), programme.coverageStart(), programme.coverageEnd(), programme.opensAt(),
                        programme.closesAt(), programme.openAt(Instant.now()), "INR")).toList();
        return new ProgrammeListResponse(items, null);
    }

    public RestrictionListResponse restrictions(ActorPrincipal actor, String siteId, String periodId) {
        if (actor.role() == ActorRole.WORKER) {
            Worker worker = worker(actor.workerId());
            if (!worker.siteId().equals(siteId)) throw notFound();
        } else if ((actor.role() == ActorRole.COORDINATOR || actor.role() == ActorRole.CONTRACTOR)
                && siteId.equals(actor.siteId())) {
            // Site-scoped actors can inspect only their assigned site.
        } else if (actor.role() != ActorRole.ADMIN) {
            throw notFound();
        }
        Worksite site = repository.findWorksite(siteId).orElseThrow(ImpactService::notFound);
        AssistanceProgramme programme = programmeForPeriod(periodId);
        Instant asOf = Instant.now();
        TimeInterval periodCoverage = new TimeInterval(programme.coverageStart(), programme.coverageEnd());
        List<RestrictionListResponse.Item> items = repository.findRestrictions(siteId, periodId).stream()
                .map(order -> order.revisions().stream().filter(revision -> !revision.publishedAt().isAfter(asOf))
                        .max(java.util.Comparator.comparingInt(RestrictionRevision::revision)).orElse(null))
                .filter(java.util.Objects::nonNull)
                .filter(revision -> !revision.revoked())
                .filter(revision -> revision.effectiveInterval().overlaps(periodCoverage))
                .filter(revision -> revision.verificationStatus() == EvidenceStatus.VERIFIED)
                .filter(revision -> revision.zoneId().equals(site.zoneId()))
                .filter(revision -> revision.districtId() == null || revision.districtId().equals(site.districtId()))
                .filter(revision -> revision.activityCodes().stream().anyMatch(site.activityCodes()::contains))
                .filter(revision -> revision.siteCategories().contains(site.category()))
                .map(revision -> new RestrictionListResponse.Item(revision.orderId(), revision.revision(), revision.authority(),
                        revision.sourceRef(), revision.publishedAt(), revision.effectiveInterval().start(),
                        revision.effectiveInterval().end(), revision.zoneId(), revision.activityCodes(),
                        revision.siteCategories(), site.exemptions().stream()
                        .filter(exemption -> exemption.orderId().equals(revision.orderId()) && exemption.revision() == revision.revision())
                        .map(WorksiteExemption::clause).toList(), "VERIFIED")).toList();
        return new RestrictionListResponse(siteId, periodId, items);
    }

    public List<IncomeLossBreakdown> snapshotLines(ActorPrincipal actor, String periodId) {
        requireWorker(actor);
        return assessShifts(worker(actor.workerId()), periodId);
    }

    public IncomeLossBreakdown assessShift(Shift shift, String periodId) {
        return incomeLossEngine.assess(shift, restrictionFor(shift, periodId));
    }

    private List<IncomeLossBreakdown> assessShifts(Worker worker, String periodId) {
        List<IncomeLossBreakdown> lines = new ArrayList<>();
        Instant asOf = Instant.now();
        for (Shift shift : repository.findShifts(worker.workerId(), periodId)) {
            Worksite site = repository.findWorksite(shift.siteId()).orElse(null);
            RestrictionAssessment assessment = restrictionEngine.evaluate(shift, site,
                    repository.findRestrictions(shift.siteId(), periodId), asOf);
            lines.add(incomeLossEngine.assess(shift, assessment));
        }
        return List.copyOf(lines);
    }

    private RestrictionAssessment restrictionFor(Shift shift, String periodId) {
        return restrictionEngine.evaluate(shift, repository.findWorksite(shift.siteId()).orElse(null),
                repository.findRestrictions(shift.siteId(), periodId), Instant.now());
    }
    private int parseShiftCursor(String cursor, String workerId, String programId, String periodId, String status) {
        if (cursor == null || cursor.isBlank()) return 0;
        try {
            String decoded = new String(java.util.Base64.getUrlDecoder().decode(cursor), java.nio.charset.StandardCharsets.UTF_8);
            String[] values = decoded.split("\\|", -1);
            if (values.length != 5 || !values[0].equals(workerId) || !values[1].equals(programId)
                    || !values[2].equals(periodId) || !values[3].equals(status)) throw new IllegalArgumentException();
            int offset = Integer.parseInt(values[4]);
            if (offset < 0) throw new IllegalArgumentException();
            return offset;
        } catch (IllegalArgumentException invalid) {
            throw bad("INVALID_CURSOR", "The shift cursor is invalid or expired.");
        }
    }
    private String shiftCursor(String workerId, String programId, String periodId, String status, int offset) {
        String value = String.join("|", workerId, programId, periodId, status, Integer.toString(offset));
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private Worker worker(String id) {
        return repository.findWorker(id).orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND,
                "PROFILE_NOT_FOUND", "Worker profile was not found."));
    }
    private AssistanceProgramme programme(String programId, String periodId) {
        return repository.findProgrammes(periodId).stream().filter(item -> item.programId().equals(programId)).findFirst()
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "PROGRAMME_NOT_FOUND", "The programme period was not found."));
    }
    private AssistanceProgramme programmeForPeriod(String periodId) {
        return repository.findProgrammes(periodId).stream().findFirst().orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND,
                "PROGRAMME_NOT_FOUND", "The programme period was not found."));
    }
    private void requireWorker(ActorPrincipal actor) {
        if (actor.role() != ActorRole.WORKER) throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "This action is not available to this role.");
    }
    private static DomainException bad(String code, String message) { return new DomainException(HttpStatus.BAD_REQUEST, code, message); }
    private static DomainException notFound() { return new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "The requested resource was not found."); }
}
