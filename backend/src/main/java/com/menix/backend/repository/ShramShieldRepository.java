package com.menix.backend.repository;

import com.menix.backend.model.AssistanceCase;
import com.menix.backend.model.CaseCreationResult;
import com.menix.backend.model.AssistanceProgramme;
import com.menix.backend.model.Correction;
import com.menix.backend.model.CalculationRevision;
import com.menix.backend.model.Restriction;
import com.menix.backend.model.Shift;
import com.menix.backend.model.Worker;
import com.menix.backend.model.Worksite;
import com.menix.backend.model.ActorPrincipal;
import com.menix.backend.model.CaseEvent;
import com.menix.backend.model.AssistanceReceipt;

import java.util.List;
import java.util.Optional;

/** Domain-specific persistence boundary; a DynamoDB adapter can replace the local demo implementation. */
public interface ShramShieldRepository {
    Optional<Worker> findWorker(String workerId);
    Worker saveWorker(Worker worker);
    Optional<Worksite> findWorksite(String siteId);
    List<Shift> findShifts(String workerId, String periodId);
    Optional<Shift> findShift(String workerId, String shiftId);
    Shift saveShift(Shift shift);
    List<Restriction> findRestrictions(String siteId, String periodId);
    List<AssistanceProgramme> findProgrammes(String periodId);
    Optional<AssistanceCase> findCase(String workerId, String programId, String periodId);
    Optional<AssistanceCase> findCaseById(String caseId);
    CaseCreationResult createCaseWithRevision(AssistanceCase assistanceCase, CalculationRevision revision);
    void saveCorrectionProposal(AssistanceCase updatedCase, Correction correction);
    Optional<Correction> findCorrection(String correctionId);
    List<CalculationRevision> findCalculationRevisions(String caseId);
    void commitCorrection(List<Shift> updatedShifts, CalculationRevision revision,
                          AssistanceCase updatedCase, Correction correction);
    List<AssistanceCase> visibleCases(ActorPrincipal actor, String period);
    List<CaseEvent> history(String caseId);
    void advance(AssistanceCase before, AssistanceCase after, CaseEvent event, AssistanceReceipt receipt,
                 String evidenceRef, ActorPrincipal actor);
    String nextCorrectionId();
    String nextCaseId();
}
