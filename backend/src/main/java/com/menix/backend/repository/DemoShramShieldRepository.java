package com.menix.backend.repository;

import com.menix.backend.enums.AssistanceStatus;
import com.menix.backend.model.CaseEvent;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.enums.CorrectionChangeType;
import com.menix.backend.exception.DomainException;
import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.PayStatus;
import com.menix.backend.model.*;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** Process-local, fixture-backed development adapter. It is never registered outside the explicit demo profile. */
@Repository
@Profile("demo")
public class DemoShramShieldRepository implements ShramShieldRepository {
    private final Map<String, List<CaseEvent>> events = new HashMap<>();
    private final java.util.Set<String> receiptKeys = new java.util.HashSet<>();
    private final Map<String, Worker> workers = new HashMap<>();
    private final Map<String, Worksite> worksites = new HashMap<>();
    private final Map<String, Shift> shifts = new HashMap<>();
    private final List<Restriction> restrictions = new ArrayList<>();
    private final List<AssistanceProgramme> programmes = new ArrayList<>();
    private final Map<String, AssistanceCase> cases = new HashMap<>();
    private final Map<String, Correction> corrections = new HashMap<>();
    private final Map<String, List<CalculationRevision>> calculationRevisions = new HashMap<>();
    private final AtomicInteger correctionSequence = new AtomicInteger(1);
    private final AtomicInteger caseSequence = new AtomicInteger(2);

    public DemoShramShieldRepository(ObjectMapper mapper,
                                     @Value("${shramshield.demo.actor-role:WORKER}") String actorRole,
                                     @Value("${shramshield.demo.fresh:${shramshield.demo.shared:false}}") boolean fresh) {
        Path fixtureRoot = findFixtureRoot();
        try {
            load(mapper, fixtureRoot, actorRole, fresh);
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("The explicit demo profile requires valid data/demo fixtures.", exception);
        }
    }

    private Path findFixtureRoot() {
        List<Path> candidates = List.of(Path.of("data", "demo"), Path.of("..", "data", "demo"));
        return candidates.stream().map(Path::toAbsolutePath).map(Path::normalize)
                .filter(Files::isDirectory).findFirst()
                .orElseThrow(() -> new IllegalStateException("data/demo fixtures were not found from the backend working directory."));
    }

    private void load(ObjectMapper mapper, Path root, String actorRole, boolean fresh) throws IOException {
        JsonNode profile = read(mapper, root, "worker-profile.json");
        String workerId = text(profile, "workerId");
        String siteId = text(profile.path("site"), "siteId");
        Worker worker = new Worker(workerId, text(profile, "displayName"), text(profile, "occupation"),
                strings(profile.path("skillCodes")), siteId, profile.path("dailyWagePaise").longValue(),
                text(profile, "preferredLanguage"), profile.path("profileVersion").intValue());
        workers.put(workerId, worker);

        for (JsonNode item : read(mapper, root, "worksites.json").path("items")) {
            List<WorksiteExemption> exemptions = new ArrayList<>();
            for (JsonNode exemption : item.path("exemptions")) {
                exemptions.add(new WorksiteExemption(text(exemption, "orderId"), exemption.path("revision").intValue(),
                        text(exemption, "clause"), text(exemption, "evidenceRef"), true));
            }
            Worksite site = new Worksite(text(item, "siteId"), text(item, "zoneId"), optionalText(item, "districtId"),
                    text(item, "category"), strings(item.path("activityCodes")), text(item, "contractorId"), exemptions, 1);
            worksites.put(site.siteId(), site);
        }

        JsonNode restrictionsFile = read(mapper, root, "restrictions.json");
        for (JsonNode item : restrictionsFile.path("items")) {
            Instant published = OffsetDateTime.parse(text(item, "publishedAt")).toInstant();
            RestrictionRevision revision = new RestrictionRevision(text(item, "orderId"), item.path("revision").intValue(),
                    text(item, "authority"), text(item, "sourceRef"), published,
                    new TimeInterval(OffsetDateTime.parse(text(item, "effectiveFrom")).toInstant(),
                            OffsetDateTime.parse(text(item, "effectiveTo")).toInstant()),
                    text(item, "zoneId"), optionalText(item, "districtId"), strings(item.path("activityCodes")),
                    strings(item.path("siteCategories")), EvidenceStatus.valueOf(text(item, "verificationStatus")), false);
            restrictions.add(new Restriction(revision.orderId(), List.of(revision)));
        }

        for (JsonNode item : read(mapper, root, "shifts.json").path("items")) {
            Instant start = OffsetDateTime.parse(text(item, "startAt")).toInstant();
            Instant end = OffsetDateTime.parse(text(item, "endAt")).toInstant();
            TimeInterval schedule = new TimeInterval(start, end);
            PayStatus pay = PayStatus.valueOf(text(item, "payStatus"));
            EvidenceStatus verification = EvidenceStatus.valueOf(text(item, "verificationStatus"));
            AttendanceEvidence attendance = new AttendanceEvidence(verification, verification == EvidenceStatus.VERIFIED,
                    verification == EvidenceStatus.VERIFIED, verification == EvidenceStatus.VERIFIED ? List.of(schedule) : List.of(),
                    pay, pay == PayStatus.UNPAID && verification == EvidenceStatus.VERIFIED ? 0L : null);
            Shift shift = new Shift(text(item, "shiftId"), workerId, text(item, "siteId"), "EXCAVATION",
                    LocalDate.parse(text(item, "workDate")), schedule, List.of(), false,
                    List.of(new WageAllocation(schedule, worker.dailyWagePaise())), item.path("evidenceVersion").intValue(), attendance);
            shifts.put(shiftKey(workerId, shift.shiftId()), shift);
        }

        for (JsonNode item : read(mapper, root, "assistance-programmes.json").path("items")) {
            programmes.add(new AssistanceProgramme(text(item, "programId"), text(item, "programLabel"),
                    text(item, "periodId"), text(item, "periodLabel"),
                    OffsetDateTime.parse(text(item, "coverageStart")).toInstant(),
                    OffsetDateTime.parse(text(item, "coverageEnd")).toInstant(),
                    OffsetDateTime.parse(text(item, "opensAt")).toInstant(),
                    OffsetDateTime.parse(text(item, "closesAt")).toInstant(), item.path("active").booleanValue()));
        }

        if (fresh) {
            caseSequence.set(1);
            return;
        }
        JsonNode finalCase = read(mapper, root, "assistance-request.json");
        List<AssistanceReceipt> receipts = new ArrayList<>();
        for (JsonNode item : finalCase.path("receipts")) {
            receipts.add(new AssistanceReceipt(text(item, "receiptId"), "SIM-PROVIDER", "SIM-RECEIPT-RC1",
                    item.path("amountPaise").longValue(), LocalDate.parse(text(item, "receivedOn")), item.path("verified").booleanValue()));
        }
        boolean coordinatorDemo = "COORDINATOR".equalsIgnoreCase(actorRole);
        AssistanceCase seeded = new AssistanceCase(text(finalCase, "caseId"), workerId, text(finalCase, "programId"),
                text(finalCase, "periodId"), AssistanceStatus.SUPPORT_RECORDED, coordinatorDemo ? 5 : 4, 1, 1_200_000L,
                finalCase.path("confirmedSupportPaise").longValue(), 700_000L, receipts,
                coordinatorDemo ? "COR-001" : null);
        cases.put(seeded.caseId(), seeded);
        receipts.forEach(receipt -> receiptKeys.add(receipt.providerId() + "/" + receipt.providerReference()));
        for (JsonNode entry : read(mapper, root, "assistance-history.json").path("items")) {
            int version = entry.path("caseVersion").intValue();
            if (version <= seeded.caseVersion()) append(seeded.caseId(), new CaseEvent(
                    text(entry, "eventId"), text(entry, "action"), AssistanceStatus.valueOf(text(entry, "status")),
                    version, entry.path("calculationRevision").intValue(), OffsetDateTime.parse(text(entry, "occurredAt")).toInstant(),
                    optionalText(entry, "reason"), version == 5 ? "COR-001" : null, version == 4 ? "RC1" : null, null, null));
        }
        if (coordinatorDemo) {
            JsonNode correctionFixture = read(mapper, root, "reviewer-correction.json");
            List<CorrectionChange> changes = new ArrayList<>();
            for (JsonNode change : correctionFixture.path("changes")) {
                changes.add(new CorrectionChange(text(change, "shiftId"), change.path("expectedEvidenceVersion").intValue(),
                        CorrectionChangeType.valueOf(text(change, "changeType")),
                        PayStatus.valueOf(text(change, "proposedPayStatus")),
                        change.path("proposedRetainedPayPaise").longValue(), null, null, null, null, null));
            }
            corrections.put(text(correctionFixture, "correctionId"), new Correction(
                    text(correctionFixture, "correctionId"), text(correctionFixture, "caseId"),
                    text(correctionFixture, "reporterId"), null,
                    com.menix.backend.enums.CorrectionStatus.valueOf(text(correctionFixture, "status")),
                    correctionFixture.path("correctionVersion").intValue(), correctionFixture.path("beforeRevision").intValue(),
                    null, correctionFixture.path("expectedCaseVersion").intValue(), text(correctionFixture, "reason"), null,
                    Instant.parse("2026-12-20T04:40:00Z"), null, changes));
            correctionSequence.set(2);
        }
        List<IncomeLossBreakdown> initialBreakdowns = shifts.values().stream().map(shift ->
                new IncomeLossBreakdown(shift.shiftId(), shift.scheduledWorkingMinutes(), worker.dailyWagePaise(), 0L,
                        worker.dailyWagePaise(), "RESTRICTION_CANCELLED_UNPAID",
                        "Synthetic verified cancelled shift from the shared fixture.", List.of())).toList();
        calculationRevisions.put(seeded.caseId(), new ArrayList<>(List.of(new CalculationRevision(seeded.caseId(), 1,
                15, 15, 0, 1_200_000L, seeded.confirmedSupportPaise(), 700_000L, Instant.parse("2026-12-20T04:45:00Z"),
                "Initial verified fixture calculation.", initialBreakdowns))));
    }

    private JsonNode read(ObjectMapper mapper, Path root, String file) throws IOException {
        return mapper.readTree(Files.readString(root.resolve(file)));
    }
    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) throw new IllegalArgumentException("Fixture field missing: " + field);
        return value.asString();
    }
    private static String optionalText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || value.asString().isBlank() ? null : value.asString();
    }
    private static Set<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(item -> values.add(item.asString()));
        return Set.copyOf(values);
    }
    private static String shiftKey(String worker, String shift) { return worker + "\u0000" + shift; }

    public synchronized Optional<Worker> findWorker(String id) { return Optional.ofNullable(workers.get(id)); }
    public synchronized Worker saveWorker(Worker worker) { workers.put(worker.workerId(), worker); return worker; }
    public synchronized Optional<Worksite> findWorksite(String id) { return Optional.ofNullable(worksites.get(id)); }
    public synchronized List<Shift> findShifts(String worker, String period) {
        AssistanceProgramme programme = programmes.stream().filter(item -> item.periodId().equals(period)).findFirst().orElse(null);
        if (programme == null) return List.of();
        LocalDate start = programme.firstCoverageDate(java.time.ZoneId.of("Asia/Kolkata"));
        LocalDate end = programme.lastCoverageDate(java.time.ZoneId.of("Asia/Kolkata"));
        return shifts.values().stream().filter(shift -> shift.workerId().equals(worker))
                .filter(shift -> !shift.workDate().isBefore(start) && !shift.workDate().isAfter(end))
                .sorted(java.util.Comparator.comparing(Shift::workDate).thenComparing(Shift::shiftId)).toList();
    }
    public synchronized Optional<Shift> findShift(String worker, String id) { return Optional.ofNullable(shifts.get(shiftKey(worker, id))); }
    public synchronized Shift saveShift(Shift shift) { shifts.put(shiftKey(shift.workerId(), shift.shiftId()), shift); return shift; }
    public synchronized List<Restriction> findRestrictions(String site, String period) { return List.copyOf(restrictions); }
    public synchronized List<AssistanceProgramme> findProgrammes(String period) {
        return programmes.stream().filter(program -> period == null || program.periodId().equals(period)).toList();
    }
    public synchronized Optional<AssistanceCase> findCase(String worker, String program, String period) {
        return cases.values().stream().filter(item -> item.workerId().equals(worker) && item.programId().equals(program)
                && item.periodId().equals(period)).findFirst();
    }
    public synchronized Optional<AssistanceCase> findCaseById(String id) { return Optional.ofNullable(cases.get(id)); }
    public synchronized CaseCreationResult createCaseWithRevision(AssistanceCase item, CalculationRevision revision) {
        Optional<AssistanceCase> existing = findCase(item.workerId(), item.programId(), item.periodId());
        if (existing.isPresent()) return new CaseCreationResult(existing.get(), false);
        if (cases.containsKey(item.caseId()) || !item.caseId().equals(revision.caseId())
                || item.calculationRevision() != revision.revision()) {
            throw new DomainException(HttpStatus.CONFLICT, "CASE_CONFLICT", "The case could not be created against the current calculation.");
        }
        cases.put(item.caseId(), item);
        append(item.caseId(), CaseEvent.of(null, item, "CASE_CREATED", null, null, null));
        calculationRevisions.put(item.caseId(), new ArrayList<>(List.of(revision)));
        return new CaseCreationResult(item, true);
    }
    public synchronized void saveCorrectionProposal(AssistanceCase updatedCase, Correction correction) {
        AssistanceCase current = cases.get(updatedCase.caseId());
        if (current == null || current.caseVersion() + 1 != updatedCase.caseVersion()
                || current.pendingCorrectionId() != null || corrections.containsKey(correction.correctionId())) {
            throw new DomainException(HttpStatus.CONFLICT, "STALE_VERSION", "The case changed before the correction could be recorded.");
        }
        append(updatedCase.caseId(), CaseEvent.of(current, updatedCase, "CORRECTION_REPORTED",
                correction.reason(), correction.correctionId(), null));
        cases.put(updatedCase.caseId(), updatedCase);
        corrections.put(correction.correctionId(), correction);
    }
    public synchronized Optional<Correction> findCorrection(String id) { return Optional.ofNullable(corrections.get(id)); }
    public synchronized List<CalculationRevision> findCalculationRevisions(String caseId) { return List.copyOf(calculationRevisions.getOrDefault(caseId, List.of())); }
    public synchronized void commitCorrection(List<Shift> updatedShifts, CalculationRevision revision,
                                              AssistanceCase updatedCase, Correction correction) {
        AssistanceCase current = cases.get(updatedCase.caseId());
        Correction currentCorrection = corrections.get(correction.correctionId());
        if (current == null || currentCorrection == null || current.caseVersion() + 1 != updatedCase.caseVersion()
                || currentCorrection.correctionVersion() + 1 != correction.correctionVersion()
                || current.calculationRevision() + (correction.status() == com.menix.backend.enums.CorrectionStatus.VERIFIED ? 1 : 0)
                != updatedCase.calculationRevision()) {
            throw new DomainException(HttpStatus.CONFLICT, "STALE_VERSION", "The case or correction changed before the review could be committed.");
        }
        if (correction.status() == com.menix.backend.enums.CorrectionStatus.VERIFIED
                && calculationRevisions.getOrDefault(revision.caseId(), List.of()).stream()
                .anyMatch(existing -> existing.revision() == revision.revision())) {
            throw new DomainException(HttpStatus.CONFLICT, "STALE_VERSION", "A calculation revision already exists.");
        }
        for (Shift updated : updatedShifts) {
            Shift stored = shifts.get(shiftKey(updated.workerId(), updated.shiftId()));
            if (stored == null || stored.evidenceVersion() + 1 != updated.evidenceVersion()) {
                throw new DomainException(HttpStatus.CONFLICT, "EVIDENCE_CHANGED", "Shift evidence changed before the review could be committed.");
            }
        }
        append(updatedCase.caseId(), CaseEvent.of(current, updatedCase, "CORRECTION_" + correction.status(),
                correction.reviewReason(), correction.correctionId(), null));
        for (Shift shift : updatedShifts) shifts.put(shiftKey(shift.workerId(), shift.shiftId()), shift);
        if (correction.status() == com.menix.backend.enums.CorrectionStatus.VERIFIED) {
            calculationRevisions.computeIfAbsent(revision.caseId(), ignored -> new ArrayList<>()).add(revision);
        }
        cases.put(updatedCase.caseId(), updatedCase);
        corrections.put(correction.correctionId(), correction);
    }
    private void append(String id, CaseEvent event) {
        events.computeIfAbsent(id, ignored -> new ArrayList<>()).add(event);
    }

    public synchronized List<CaseEvent> history(String id) {
        return List.copyOf(events.getOrDefault(id, List.of()));
    }

    public synchronized List<AssistanceCase> visibleCases(ActorPrincipal actor, String period) {
        return cases.values().stream().filter(actor::permits)
                .filter(c -> period == null || period.equals(c.periodId()))
                .sorted(java.util.Comparator.comparing(AssistanceCase::caseId)).toList();
    }

    public synchronized void advance(AssistanceCase before, AssistanceCase after, CaseEvent event,
                                     AssistanceReceipt receipt, String evidenceRef, ActorPrincipal actor) {
        if (!before.equals(cases.get(before.caseId())) || !actor.permits(before)
                || !before.caseId().equals(after.caseId())
                || after.caseVersion() != before.caseVersion() + 1
                || event.caseVersion() != after.caseVersion()) {
            throw new DomainException(HttpStatus.CONFLICT, "STALE_VERSION", "Refresh the case before continuing.");
        }
        boolean validTransition = receipt == null
                ? (before.status() == AssistanceStatus.SUBMITTED && after.status() == AssistanceStatus.UNDER_REVIEW
                    || before.status() == AssistanceStatus.UNDER_REVIEW && after.status() == AssistanceStatus.ACCEPTED)
                : (before.status() == AssistanceStatus.ACCEPTED || before.status() == AssistanceStatus.SUPPORT_RECORDED)
                    && after.status() == AssistanceStatus.SUPPORT_RECORDED;
        if (!validTransition || receipt == null
                && (before.confirmedSupportPaise() != after.confirmedSupportPaise()
                    || !before.receipts().equals(after.receipts()))) {
            throw new DomainException(HttpStatus.CONFLICT, "INVALID_TRANSITION", "The requested case transition is not available.");
        }
        String receiptKey = receipt == null ? null : receipt.providerId() + "/" + receipt.providerReference();
        if (receipt != null && receiptKeys.contains(receiptKey)) {
            throw new DomainException(HttpStatus.CONFLICT, "DUPLICATE_RECEIPT", "This receipt is already recorded.");
        }
        if (receipt != null && (!after.receipts().contains(receipt)
                || after.confirmedSupportPaise() != Math.addExact(before.confirmedSupportPaise(), receipt.amountPaise()))) {
            throw new IllegalArgumentException("Receipt and case totals must be committed together.");
        }
        cases.put(after.caseId(), after);
        if (receiptKey != null) receiptKeys.add(receiptKey);
        append(after.caseId(), event);
    }

    public String nextCorrectionId() { return "COR-" + String.format("%03d", correctionSequence.getAndIncrement()); }
    public String nextCaseId() { return "REQ-" + String.format("%03d", caseSequence.getAndIncrement()); }
}
