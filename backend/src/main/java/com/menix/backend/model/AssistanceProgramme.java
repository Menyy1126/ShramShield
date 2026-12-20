package com.menix.backend.model;

import java.time.Instant;

public record AssistanceProgramme(String programId, String name, String periodId, String periodLabel,
                                  Instant coverageStart, Instant coverageEnd, Instant opensAt,
                                  Instant closesAt, boolean active) {
    public AssistanceProgramme {
        if (programId == null || programId.isBlank() || name == null || name.isBlank() || periodId == null
                || periodId.isBlank() || periodLabel == null || periodLabel.isBlank() || coverageStart == null
                || coverageEnd == null || opensAt == null || closesAt == null || !coverageStart.isBefore(coverageEnd)
                || !opensAt.isBefore(closesAt)) {
            throw new IllegalArgumentException("Programme identity and valid period are required.");
        }
    }

    public java.time.LocalDate firstCoverageDate(java.time.ZoneId zone) { return coverageStart.atZone(zone).toLocalDate(); }
    public java.time.LocalDate lastCoverageDate(java.time.ZoneId zone) {
        var end = coverageEnd.atZone(zone);
        return end.toLocalTime().equals(java.time.LocalTime.MIDNIGHT)
                ? end.toLocalDate().minusDays(1) : end.toLocalDate();
    }
    public boolean openAt(Instant instant) { return active && !instant.isBefore(opensAt) && !instant.isAfter(closesAt); }
}
