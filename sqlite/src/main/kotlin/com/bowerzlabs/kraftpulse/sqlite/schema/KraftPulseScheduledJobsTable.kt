package com.bowerzlabs.kraftpulse.sqlite.schema

import org.jetbrains.exposed.v1.core.Table
import java.time.Instant

/**
 * Scheduled and background job executions captured by KraftPulse.
 */
object KraftPulseScheduledJobsTable : Table("scheduled_job_events") {
    val id = varchar("id", 128)
    val requestId = text("request_id").nullable().index()
    val traceId = text("trace_id").index()
    val spanId = text("span_id")
    val applicationName = text("application_name")
    val jobName = text("job_name").index()
    val jobGroup = text("job_group").nullable()
    val cronExpression = text("cron_expression").nullable()
    val executionType = text("execution_type")
    val threadName = text("thread_name").nullable()
    val durationMs = long("duration_ms")
    val status = text("status")
    val isError = integer("is_error")
    val errorType = text("error_type").nullable()
    val errorMessage = text("error_message").nullable()
    val lastSuccessfulRun = text("last_successful_run").nullable()
    val startedAt = text("started_at")
    val startedAtMs = long("started_at_ms").index()
    val eventTimestamp = text("event_timestamp").clientDefault { Instant.now().toString() }

    override val primaryKey = PrimaryKey(id)
}