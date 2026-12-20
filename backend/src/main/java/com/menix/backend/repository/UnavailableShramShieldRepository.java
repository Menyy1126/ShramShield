package com.menix.backend.repository;

import com.menix.backend.exception.DomainException;
import com.menix.backend.model.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@Profile("!demo")
public class UnavailableShramShieldRepository implements ShramShieldRepository {
    private DomainException unavailable() {
        return new DomainException(HttpStatus.SERVICE_UNAVAILABLE, "PERSISTENCE_UNAVAILABLE",
                "Business data persistence is not configured.", true);
    }
    public Optional<Worker> findWorker(String id) { throw unavailable(); }
    public Worker saveWorker(Worker worker) { throw unavailable(); }
    public Optional<Worksite> findWorksite(String id) { throw unavailable(); }
    public List<Shift> findShifts(String worker, String period) { throw unavailable(); }
    public Optional<Shift> findShift(String worker, String id) { throw unavailable(); }
    public Shift saveShift(Shift shift) { throw unavailable(); }
    public List<Restriction> findRestrictions(String site, String period) { throw unavailable(); }
    public List<AssistanceProgramme> findProgrammes(String period) { throw unavailable(); }
    public Optional<AssistanceCase> findCase(String worker, String program, String period) { throw unavailable(); }
    public Optional<AssistanceCase> findCaseById(String id) { throw unavailable(); }
    public CaseCreationResult createCaseWithRevision(AssistanceCase assistanceCase, CalculationRevision revision) { throw unavailable(); }
    public void saveCorrectionProposal(AssistanceCase updatedCase, Correction correction) { throw unavailable(); }
    public Optional<Correction> findCorrection(String id) { throw unavailable(); }
    public List<CalculationRevision> findCalculationRevisions(String id) { throw unavailable(); }
    public void commitCorrection(List<Shift> updatedShifts, CalculationRevision revision,
                                 AssistanceCase updatedCase, Correction correction) { throw unavailable(); }
    public List<AssistanceCase> visibleCases(ActorPrincipal actor, String period) { throw unavailable(); }
    public List<CaseEvent> history(String caseId) { throw unavailable(); }
    public void advance(AssistanceCase before, AssistanceCase after, CaseEvent event, AssistanceReceipt receipt,
                 String evidenceRef, ActorPrincipal actor) { throw unavailable(); }
    public String nextCorrectionId() { throw unavailable(); }
    public String nextCaseId() { throw unavailable(); }
}
