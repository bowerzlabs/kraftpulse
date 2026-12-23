package com.bowerzlabs.kraftpulse.sqlite.schema

import org.jetbrains.exposed.v1.core.Table

/** Module: sqlite. One row per captured SQL statement. */
object KraftPulseQueriesTable : Table("kraftpulse_queries") {
    val id = varchar("id", 64)
    val requestId = varchar("request_id", 64).nullable()
    val traceId = varchar("trace_id", 64).nullable()
    val spanId = varchar("span_id", 64).nullable()
    val parentSpanId = varchar("parent_span_id", 64).nullable()
    val applicationName = varchar("application_name", 255).nullable()
    val databaseType = varchar("database_type", 64).nullable()
    val databaseName = varchar("database_name", 255).nullable()
    val host = varchar("host", 255).nullable()
    val port = integer("port")
    val dbUser = varchar("db_user", 255).nullable()
    val rawQuery = text("raw_query").nullable()
    val normalizedQuery = text("normalized_query").nullable()
    val operationType = varchar("operation_type", 32).nullable()
    val repositoryClass = varchar("repository_class", 512).nullable()
    val repositoryMethod = varchar("repository_method", 255).nullable()
    val durationMs = long("duration_ms")
    val durationNanos = long("duration_nanos")
    val rowsReturned = long("rows_returned")
    val affectedRows = long("affected_rows")
    val transactionId = varchar("transaction_id", 255).nullable()
    val isSlow = integer("is_slow")
    val isNPlusOneSuspect = integer("is_n_plus_one_suspect")
    val errorType = varchar("error_type", 512).nullable()
    val errorMessage = text("error_message").nullable()
    val startedAt = varchar("started_at", 64)
    /** Epoch millis, used for ordering and retention (ISO strings do not sort reliably). */
    val startedAtMs = long("started_at_ms")

    override val primaryKey = PrimaryKey(id)
}