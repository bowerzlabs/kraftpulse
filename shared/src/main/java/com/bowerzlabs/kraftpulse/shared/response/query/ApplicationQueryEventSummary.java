package com.bowerzlabs.kraftpulse.shared.response.query;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationQueryEvent;

import java.time.Instant;

/**
 * Lightweight summary DTO representation of an {@link ApplicationQueryEvent} optimized for list views, tables, and telemetry feeds.
 */
public record ApplicationQueryEventSummary(
        String id,
        String traceId,
        String applicationName,
        String databaseType,
        String operationType,
        String repositoryClass,
        String repositoryMethod,
        String normalizedQuery,
        long durationMs,
        boolean isSlow,
        boolean isNPlusOneSuspect,
        boolean isError,
        Instant startedAt
) {
    public static ApplicationQueryEventSummary from(ApplicationQueryEvent event) {
        if (event == null) {
            return null;
        }
        return new ApplicationQueryEventSummary(
                event.id(),
                event.traceId(),
                event.applicationName(),
                event.databaseType(),
                event.operationType(),
                event.repositoryClass(),
                event.repositoryMethod(),
                event.normalizedQuery(),
                event.durationMs(),
                event.isSlow(),
                event.isNPlusOneSuspect(),
                event.isError(),
                event.startedAt()
        );
    }
}