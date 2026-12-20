package com.menix.backend.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** A non-empty half-open interval [start, end). */
public record TimeInterval(Instant start, Instant end) implements Comparable<TimeInterval> {

    public TimeInterval {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("Interval end must be after start.");
        }
    }

    public boolean contains(Instant instant) {
        return !instant.isBefore(start) && instant.isBefore(end);
    }

    public boolean overlaps(TimeInterval other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    public Optional<TimeInterval> intersection(TimeInterval other) {
        Instant intersectionStart = start.isAfter(other.start) ? start : other.start;
        Instant intersectionEnd = end.isBefore(other.end) ? end : other.end;
        return intersectionStart.isBefore(intersectionEnd)
                ? Optional.of(new TimeInterval(intersectionStart, intersectionEnd))
                : Optional.empty();
    }

    public long durationMinutesExact() {
        Duration duration = Duration.between(start, end);
        if (duration.getNano() != 0 || duration.getSeconds() % 60 != 0) {
            throw new IllegalArgumentException("Shift and evidence boundaries must use whole minutes.");
        }
        return duration.toMinutes();
    }

    @Override
    public int compareTo(TimeInterval other) {
        int startOrder = start.compareTo(other.start);
        return startOrder != 0 ? startOrder : end.compareTo(other.end);
    }
}
