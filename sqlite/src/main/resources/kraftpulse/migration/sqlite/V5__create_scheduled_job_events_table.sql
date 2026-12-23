CREATE TABLE IF NOT EXISTS scheduled_job_events (
                                                    id                  VARCHAR(128) PRIMARY KEY NOT NULL,
    request_id          VARCHAR(128),
    trace_id            VARCHAR(128) NOT NULL,
    span_id             VARCHAR(64)  NOT NULL,
    application_name    VARCHAR(255) NOT NULL,
    job_name            VARCHAR(255) NOT NULL,
    job_group           VARCHAR(255),
    cron_expression     VARCHAR(255),
    execution_type      VARCHAR(64)  NOT NULL,
    thread_name         VARCHAR(255),
    duration_ms         BIGINT       NOT NULL,
    status              VARCHAR(64)  NOT NULL,
    is_error            INTEGER      NOT NULL DEFAULT 0,
    error_type          VARCHAR(512),
    error_message       TEXT,
    last_successful_run VARCHAR(64),
    started_at          VARCHAR(64)  NOT NULL,
    started_at_ms       BIGINT       NOT NULL,
    event_timestamp     VARCHAR(64)  NOT NULL
    );

CREATE INDEX IF NOT EXISTS idx_scheduled_job_events_request_id
    ON scheduled_job_events (request_id);

CREATE INDEX IF NOT EXISTS idx_scheduled_job_events_trace_id
    ON scheduled_job_events (trace_id);

CREATE INDEX IF NOT EXISTS idx_scheduled_job_events_job_name
    ON scheduled_job_events (job_name);

CREATE INDEX IF NOT EXISTS idx_scheduled_job_events_started_at_ms
    ON scheduled_job_events (started_at_ms);