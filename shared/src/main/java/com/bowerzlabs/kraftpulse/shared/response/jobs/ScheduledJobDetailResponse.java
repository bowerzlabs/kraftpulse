package com.bowerzlabs.kraftpulse.shared.response.jobs;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationJobScheduledJobEvent;

import java.time.Instant;

public record ScheduledJobDetailResponse(
        String id,
        String traceId,
        String spanId,
        String applicationName,
        String jobName,
        String jobGroup,
        String cronExpression,
        String executionType,
        String threadName,
        long durationMs,
        String status,
        boolean error,
        String errorType,
        String errorMessage,
        Instant lastSuccessfulRun,
        Instant timestamp
) {
    public static ScheduledJobDetailResponse from(ApplicationJobScheduledJobEvent e) {
        return new ScheduledJobDetailResponse(
                e.id(),
                e.traceId(),
                e.spanId(),
                e.applicationName(),
                e.jobName(),
                e.jobGroup(),
                e.cronExpression(),
                e.executionType(),
                e.threadName(),
                e.durationMs(),
                e.status(),
                e.isError(),
                e.errorType(),
                e.errorMessage(),
                e.lastSuccessfulRun(),
                e.timestamp()
        );
    }
}