package com.bowerzlabs.kraftpulse.shared.response.jobs;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationJobScheduledJobEvent;

import java.time.Instant;

public record ScheduledJobSummaryResponse(
        String id,
        String requestId,
        String traceId,
        String jobName,
        String jobGroup,
        String executionType,
        String cronExpression,
        long durationMs,
        String status,
        boolean error,
        Instant timestamp
) {
    public static ScheduledJobSummaryResponse from(ApplicationJobScheduledJobEvent e) {
        return new ScheduledJobSummaryResponse(
                e.id(),
                e.requestId(),
                e.traceId(),
                e.jobName(),
                e.jobGroup(),
                e.executionType(),
                e.cronExpression(),
                e.durationMs(),
                e.status(),
                e.isError(),
                e.timestamp()
        );
    }
}