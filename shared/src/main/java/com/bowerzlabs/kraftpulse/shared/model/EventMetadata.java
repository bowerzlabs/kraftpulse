package com.bowerzlabs.kraftpulse.shared.model;

import java.time.Instant;
import java.util.UUID;

public record EventMetadata(
        String eventId,
        Instant timestamp,
        String applicationName,
        String traceId,
        String spanId
) {

    /**
     * Factory method generating a unique eventId and current Instant timestamp.
     */
    public static EventMetadata create(String applicationName, String traceId, String spanId) {
        return new EventMetadata(
                UUID.randomUUID().toString(),
                Instant.now(),
                applicationName,
                traceId,
                spanId
        );
    }

    /**
     * Fallback factory method for standalone events without active trace context.
     */
    public static EventMetadata create(String applicationName) {
        String defaultId = UUID.randomUUID().toString();
        return new EventMetadata(
                defaultId,
                Instant.now(),
                applicationName,
                defaultId, // traceId defaults to eventId when un-correlated
                null      // spanId
        );
    }
}