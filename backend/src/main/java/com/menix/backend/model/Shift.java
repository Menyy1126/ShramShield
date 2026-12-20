package com.menix.backend.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public record Shift(
        String shiftId,
        String workerId,
        String siteId,
        String activityCode,
        LocalDate workDate,
        TimeInterval scheduledInterval,
        List<TimeInterval> breaks,
        boolean regularHoliday,
        List<WageAllocation> wageAllocations,
        int evidenceVersion,
        AttendanceEvidence attendance
) {
    public Shift {
        requireText(shiftId, "shiftId");
        requireText(workerId, "workerId");
        requireText(siteId, "siteId");
        requireText(activityCode, "activityCode");
        if (workDate == null || scheduledInterval == null || evidenceVersion <= 0 || attendance == null) {
            throw new IllegalArgumentException("Shift date, interval, evidence version and attendance are required.");
        }
        breaks = immutableIntervalsInsideSchedule(breaks, scheduledInterval, "breaks");
        wageAllocations = List.copyOf(wageAllocations);
        validateNonOverlappingWageAllocations(wageAllocations);
        if (wageAllocations.stream().anyMatch(allocation ->
                scheduledInterval.intersection(allocation.interval()).filter(allocation.interval()::equals).isEmpty())) {
            throw new IllegalArgumentException("Wage allocations must be inside the scheduled shift.");
        }
        for (TimeInterval cancelled : attendance.cancelledIntervals()) {
            if (scheduledInterval.intersection(cancelled).filter(cancelled::equals).isEmpty()) {
                throw new IllegalArgumentException("Cancelled intervals must be inside the scheduled shift.");
            }
            if (breaks.stream().anyMatch(cancelled::overlaps)) {
                throw new IllegalArgumentException("Cancelled intervals cannot include unpaid breaks.");
            }
        }
        validateDisjoint(attendance.cancelledIntervals(), "cancelled intervals");
    }

    public int scheduledWorkingMinutes() {
        long scheduled = scheduledInterval.durationMinutesExact();
        long unpaidBreaks = breaks.stream().mapToLong(TimeInterval::durationMinutesExact).sum();
        return Math.toIntExact(scheduled - unpaidBreaks);
    }

    public Shift withAttendance(AttendanceEvidence updatedAttendance) {
        return new Shift(shiftId, workerId, siteId, activityCode, workDate, scheduledInterval, breaks,
                regularHoliday, wageAllocations, Math.addExact(evidenceVersion, 1), updatedAttendance);
    }

    public Shift withVerifiedShiftPay(long updatedPayPaise) {
        if (wageAllocations.size() != 1 || !wageAllocations.getFirst().interval().equals(scheduledInterval)) {
            throw new IllegalArgumentException("A wage correction requires one whole-shift allocation.");
        }
        return new Shift(shiftId, workerId, siteId, activityCode, workDate, scheduledInterval, breaks,
                regularHoliday, List.of(new WageAllocation(scheduledInterval, updatedPayPaise)),
                Math.addExact(evidenceVersion, 1), attendance);
    }

    private static List<TimeInterval> immutableIntervalsInsideSchedule(
            List<TimeInterval> intervals,
            TimeInterval schedule,
            String name
    ) {
        List<TimeInterval> copy = intervals.stream().sorted().toList();
        if (copy.stream().anyMatch(interval -> schedule.intersection(interval).filter(interval::equals).isEmpty())) {
            throw new IllegalArgumentException(name + " must be inside the scheduled shift.");
        }
        validateDisjoint(copy, name);
        return copy;
    }

    private static void validateNonOverlappingWageAllocations(List<WageAllocation> allocations) {
        List<TimeInterval> ordered = allocations.stream().map(WageAllocation::interval).sorted().toList();
        validateDisjoint(ordered, "wage allocations");
    }

    private static void validateDisjoint(List<TimeInterval> intervals, String name) {
        List<TimeInterval> ordered = new ArrayList<>(intervals);
        ordered.sort(Comparator.naturalOrder());
        for (int index = 1; index < ordered.size(); index++) {
            if (ordered.get(index - 1).overlaps(ordered.get(index))) {
                throw new IllegalArgumentException(name + " cannot overlap.");
            }
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required.");
        }
    }
}
