package com.factory.util;

import com.factory.dto.EventRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

public final class EventValidator {
    public static final long MAX_DURATION_MS = Duration.ofHours(6).toMillis();
    private static final Duration MAX_FUTURE_SKEW = Duration.ofMinutes(15);

    private EventValidator() {
    }

    public static Optional<String> validate(EventRequest request, Instant now) {
        if (request.getDurationMs() < 0) {
            return Optional.of("durationMs must be >= 0");
        }
        if (request.getDurationMs() > MAX_DURATION_MS) {
            return Optional.of("durationMs must be <= 6 hours");
        }
        if (request.getEventTime() == null) {
            return Optional.of("eventTime is required");
        }
        if (request.getEventTime().isAfter(now.plus(MAX_FUTURE_SKEW))) {
            return Optional.of("eventTime is too far in the future");
        }
        if (request.getEventId() == null || request.getEventId().isBlank()) {
            return Optional.of("eventId is required");
        }
        if (request.getMachineId() == null || request.getMachineId().isBlank()) {
            return Optional.of("machineId is required");
        }
        if (request.getPayloadHash() == null || request.getPayloadHash().isBlank()) {
            return Optional.of("payloadHash is required");
        }
        return Optional.empty();
    }
}
