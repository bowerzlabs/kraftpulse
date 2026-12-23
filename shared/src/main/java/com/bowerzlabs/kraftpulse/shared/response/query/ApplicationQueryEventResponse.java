package com.bowerzlabs.kraftpulse.shared.response.query;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationQueryEvent;

import java.time.Instant;


/**
 * Detailed DTO representation of an {@link ApplicationQueryEvent} for API and dashboard responses.
 */
public record ApplicationQueryEventResponse(
        String id,
        String traceId,
        String spanId,
        String parentSpanId,
        String applicationName,
        String databaseType,
        String databaseName,
        String host,
        int port,
        String dbUser,
        String rawQuery,
        String normalizedQuery,
        String operationType,
        String repositoryClass,
        String repositoryMethod,
        long durationMs,
        long durationNanos,
        long rowsReturned,
        long affectedRows,
        String transactionId,
        boolean isSlow,
        boolean isNPlusOneSuspect,
        boolean isError,
        String errorType,
        String errorMessage,
        Instant startedAt
) {
    public static ApplicationQueryEventResponse from(ApplicationQueryEvent event) {
        if (event == null) {
            return null;
        }
        return new ApplicationQueryEventResponse(
                event.id(),
                event.traceId(),
                event.spanId(),
                event.parentSpanId(),
                event.applicationName(),
                event.databaseType(),
                event.databaseName(),
                event.host(),
                event.port(),
                event.dbUser(),
                event.rawQuery(),
                event.normalizedQuery(),
                event.operationType(),
                event.repositoryClass(),
                event.repositoryMethod(),
                event.durationMs(),
                event.durationNanos(),
                event.rowsReturned(),
                event.affectedRows(),
                event.transactionId(),
                event.isSlow(),
                event.isNPlusOneSuspect(),
                event.isError(),
                event.errorType(),
                event.errorMessage(),
                event.startedAt()
        );
    }
}
