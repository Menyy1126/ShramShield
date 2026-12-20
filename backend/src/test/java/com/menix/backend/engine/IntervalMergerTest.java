package com.menix.backend.engine;

import com.menix.backend.model.TimeInterval;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntervalMergerTest {
    @Test
    void overlappingIntervalsCountTheirUnionOnlyOnce() {
        var unique = IntervalMerger.merge(List.of(interval("09:00", "13:00"), interval("11:00", "15:00")));
        assertEquals(1, unique.size());
        assertEquals(360, IntervalMerger.minutes(unique));
    }

    @Test
    void nestedRepeatedAndAdjacentIntervalsMergeWithoutAddingDuplicateMinutes() {
        var unique = IntervalMerger.merge(List.of(interval("09:00", "15:00"), interval("10:00", "11:00"),
                interval("09:00", "15:00"), interval("15:00", "16:00")));
        assertEquals(List.of(interval("09:00", "16:00")), unique);
        assertEquals(420, IntervalMerger.minutes(unique));
    }

    @Test
    void intervalsOutsideTheShiftDoNotIntersectAndBreaksAreRemoved() {
        var schedule = interval("09:00", "17:00");
        var outside = interval("17:00", "18:00");
        assertEquals(List.of(), IntervalMerger.intersect(List.of(schedule), List.of(outside)));
        assertEquals(List.of(interval("09:00", "12:00"), interval("13:00", "17:00")),
                IntervalMerger.subtract(List.of(schedule), List.of(interval("12:00", "13:00"))));
    }

    @Test
    void subtractionHandlesMultipleDisjointBaseAndExclusionIntervals() {
        var base = List.of(interval("09:00", "10:00"), interval("11:00", "13:00"));
        var excluded = List.of(interval("08:00", "09:30"), interval("11:30", "12:00"));
        assertEquals(List.of(interval("09:30", "10:00"), interval("11:00", "11:30"), interval("12:00", "13:00")),
                IntervalMerger.subtract(base, excluded));
    }

    private TimeInterval interval(String from, String to) {
        return new TimeInterval(Instant.parse("2026-12-20T" + from + ":00Z"), Instant.parse("2026-12-20T" + to + ":00Z"));
    }
}
