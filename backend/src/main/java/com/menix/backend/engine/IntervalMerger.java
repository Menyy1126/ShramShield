package com.menix.backend.engine;

import com.menix.backend.model.TimeInterval;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Utilities for half-open intervals. Adjacent intervals are coalesced because their union is continuous. */
public final class IntervalMerger {
    private IntervalMerger() { }

    /** O(n log n) time for sorting and O(n) auxiliary/output space. */
    public static List<TimeInterval> merge(List<TimeInterval> intervals) {
        if (intervals.isEmpty()) return List.of();
        List<TimeInterval> sorted = intervals.stream().sorted().toList();
        List<TimeInterval> merged = new ArrayList<>();
        TimeInterval current = sorted.getFirst();
        for (int index = 1; index < sorted.size(); index++) {
            TimeInterval next = sorted.get(index);
            if (!next.start().isAfter(current.end())) {
                current = new TimeInterval(current.start(), current.end().isAfter(next.end()) ? current.end() : next.end());
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        return List.copyOf(merged);
    }

    /** Normalizes both inputs, then intersects them in O(n log n + m log m) time and O(n + m) space. */
    public static List<TimeInterval> intersect(List<TimeInterval> left, List<TimeInterval> right) {
        List<TimeInterval> a = merge(left);
        List<TimeInterval> b = merge(right);
        List<TimeInterval> result = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < a.size() && j < b.size()) {
            a.get(i).intersection(b.get(j)).ifPresent(result::add);
            if (a.get(i).end().isBefore(b.get(j).end())) i++; else j++;
        }
        return List.copyOf(result);
    }

    /** Normalizes both inputs and subtracts in O(n log n + m log m) time and O(n + m) space. */
    public static List<TimeInterval> subtract(List<TimeInterval> base, List<TimeInterval> excluded) {
        List<TimeInterval> normalizedBase = merge(base);
        List<TimeInterval> normalizedExcluded = merge(excluded);
        List<TimeInterval> result = new ArrayList<>();
        int excludedIndex = 0;
        for (TimeInterval interval : normalizedBase) {
            while (excludedIndex < normalizedExcluded.size()
                    && !normalizedExcluded.get(excludedIndex).end().isAfter(interval.start())) excludedIndex++;
            var cursor = interval.start();
            int index = excludedIndex;
            while (index < normalizedExcluded.size() && normalizedExcluded.get(index).start().isBefore(interval.end())) {
                TimeInterval removal = normalizedExcluded.get(index);
                if (removal.start().isAfter(cursor)) {
                    Instant segmentEnd = removal.start().isBefore(interval.end()) ? removal.start() : interval.end();
                    result.add(new TimeInterval(cursor, segmentEnd));
                }
                if (removal.end().isAfter(cursor)) cursor = removal.end();
                if (!cursor.isBefore(interval.end())) break;
                index++;
            }
            excludedIndex = index;
            if (cursor.isBefore(interval.end())) result.add(new TimeInterval(cursor, interval.end()));
        }
        return List.copyOf(result);
    }

    public static int minutes(List<TimeInterval> intervals) {
        long total = 0;
        for (TimeInterval interval : intervals) total = Math.addExact(total, interval.durationMinutesExact());
        return Math.toIntExact(total);
    }
}
