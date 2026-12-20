package com.menix.backend.engine;

import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.RestrictionClassification;
import com.menix.backend.model.Restriction;
import com.menix.backend.model.RestrictionAssessment;
import com.menix.backend.model.RestrictionReference;
import com.menix.backend.model.RestrictionRevision;
import com.menix.backend.model.Shift;
import com.menix.backend.model.TimeInterval;
import com.menix.backend.model.Worksite;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class RestrictionEngine {
    public RestrictionAssessment evaluate(Shift shift, Worksite worksite,
                                          List<Restriction> restrictions, Instant asOf) {
        Objects.requireNonNull(shift, "shift");
        Objects.requireNonNull(restrictions, "restrictions");
        Objects.requireNonNull(asOf, "asOf");
        if (worksite == null) {
            return result(RestrictionClassification.PENDING_REVIEW, List.of(), List.of(),
                    "WORKSITE_INFORMATION_MISSING", "Worksite details are needed to verify the applicable orders.");
        }
        if (!shift.siteId().equals(worksite.siteId())) {
            return result(RestrictionClassification.PENDING_REVIEW, List.of(), List.of(),
                    "WORKSITE_MISMATCH", "The shift and worksite records do not match.");
        }
        if ("UNKNOWN".equalsIgnoreCase(worksite.zoneId()) || "UNKNOWN".equalsIgnoreCase(worksite.category())
                || worksite.activityCodes().isEmpty() || !worksite.activityCodes().contains(shift.activityCode())) {
            return result(RestrictionClassification.PENDING_REVIEW, List.of(), List.of(),
                    "WORKSITE_SCOPE_UNVERIFIED", "Worksite zone, category or activity scope needs verification.");
        }

        List<TimeInterval> workingIntervals = IntervalMerger.subtract(List.of(shift.scheduledInterval()), shift.breaks());
        List<TimeInterval> applicable = new ArrayList<>();
        Map<String, RestrictionReference> references = new LinkedHashMap<>();
        boolean pending = false;
        boolean verifiedExemption = false;

        for (Restriction order : restrictions) {
            RestrictionRevision revision = order.revisions().stream()
                    .filter(candidate -> !candidate.publishedAt().isAfter(asOf))
                    .max(Comparator.comparingInt(RestrictionRevision::revision))
                    .orElse(null);
            if (revision == null || revision.revoked() || !revision.effectiveInterval().overlaps(shift.scheduledInterval())) continue;
            if (!scopeMatches(revision, worksite, shift)) continue;
            if (revision.districtId() != null && worksite.districtId() == null) {
                pending = true;
                references.put(revision.orderId(), new RestrictionReference(revision.orderId(), revision.revision(), revision.sourceRef()));
                continue;
            }
            references.put(revision.orderId(), new RestrictionReference(revision.orderId(), revision.revision(), revision.sourceRef()));
            if (revision.verificationStatus() != EvidenceStatus.VERIFIED) {
                pending = true;
                continue;
            }
            WorksiteExemptionMatch exemption = exemption(worksite, revision.orderId(), revision.revision());
            if (exemption == WorksiteExemptionMatch.VERIFIED) {
                verifiedExemption = true;
                continue;
            }
            if (exemption == WorksiteExemptionMatch.UNVERIFIED) {
                pending = true;
                continue;
            }
            revision.effectiveInterval().intersection(shift.scheduledInterval()).ifPresent(applicable::add);
        }

        List<RestrictionReference> refs = List.copyOf(references.values());
        if (pending) {
            List<TimeInterval> confirmed = IntervalMerger.intersect(workingIntervals, applicable);
            return result(RestrictionClassification.PENDING_REVIEW, confirmed, refs,
                    "RESTRICTION_VERIFICATION_PENDING", "An applicable order or exemption still needs verification.");
        }
        List<TimeInterval> affected = IntervalMerger.intersect(workingIntervals, applicable);
        if (affected.isEmpty()) {
            if (verifiedExemption && applicable.isEmpty()) {
                return result(RestrictionClassification.EXEMPT, List.of(), refs,
                        "VERIFIED_EXEMPTION", "The worksite has a verified exemption for the applicable order.");
            }
            return result(RestrictionClassification.UNAFFECTED, List.of(), refs,
                    "NO_APPLICABLE_RESTRICTION", "No verified restriction overlaps this worksite activity and shift.");
        }
        int minutes = IntervalMerger.minutes(affected);
        return new RestrictionAssessment(RestrictionClassification.AFFECTED, affected, minutes, refs,
                "VERIFIED_RESTRICTION_OVERLAP",
                "Verified construction restrictions overlap " + minutes + " scheduled working minutes; overlapping orders are counted once.");
    }

    private boolean scopeMatches(RestrictionRevision revision, Worksite worksite, Shift shift) {
        if (!revision.zoneId().equals(worksite.zoneId())) return false;
        if (revision.districtId() != null && worksite.districtId() != null
                && !revision.districtId().equals(worksite.districtId())) return false;
        return revision.activityCodes().contains(shift.activityCode())
                && revision.siteCategories().contains(worksite.category());
    }

    private WorksiteExemptionMatch exemption(Worksite site, String orderId, int revision) {
        var entries = site.exemptions().stream()
                .filter(item -> item.orderId().equals(orderId) && item.revision() == revision).toList();
        if (entries.isEmpty()) return WorksiteExemptionMatch.NONE;
        return entries.stream().anyMatch(item -> item.verified() && item.evidenceRef() != null && !item.evidenceRef().isBlank())
                ? WorksiteExemptionMatch.VERIFIED : WorksiteExemptionMatch.UNVERIFIED;
    }

    private RestrictionAssessment result(RestrictionClassification classification, List<TimeInterval> intervals,
                                         List<RestrictionReference> references, String code, String explanation) {
        return new RestrictionAssessment(classification, intervals, IntervalMerger.minutes(intervals), references, code, explanation);
    }

    private enum WorksiteExemptionMatch { NONE, VERIFIED, UNVERIFIED }
}
