package com.bowerzlabs.kraftpulse.sqlite.storage

import com.bowerzlabs.kraftpulse.shared.config.StorageSettings
import com.bowerzlabs.kraftpulse.shared.constants.HttpMethod
import com.bowerzlabs.kraftpulse.shared.model.*
import com.bowerzlabs.kraftpulse.shared.response.PagedTelemetryResponse
import com.bowerzlabs.kraftpulse.shared.response.exceptions.ExceptionSummaryResponse
import com.bowerzlabs.kraftpulse.shared.response.jobs.ScheduledJobSummaryResponse
import com.bowerzlabs.kraftpulse.shared.response.outbound.OutboundHttpEventDetailResponse
import com.bowerzlabs.kraftpulse.shared.response.outbound.OutboundHttpEventSummaryResponse
import com.bowerzlabs.kraftpulse.shared.response.query.ApplicationQueryEventSummary
import com.bowerzlabs.kraftpulse.shared.response.query.SlowQueryStat
import com.bowerzlabs.kraftpulse.shared.response.requests.InboundHttpEventDetailResponse
import com.bowerzlabs.kraftpulse.shared.response.requests.InboundHttpEventSummaryResponse
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore
import com.bowerzlabs.kraftpulse.sqlite.config.SqliteDatabaseFactory
import com.bowerzlabs.kraftpulse.sqlite.schema.KraftPulseExceptionsTable
import com.bowerzlabs.kraftpulse.sqlite.schema.KraftPulseOutboundHttpCallsTable
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.avg
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*
import com.bowerzlabs.kraftpulse.sqlite.schema.KraftPulseInboundHttpRequestsEventsTable as Events
import com.bowerzlabs.kraftpulse.sqlite.schema.KraftPulseQueriesTable as Queries
import com.bowerzlabs.kraftpulse.sqlite.schema.KraftPulseScheduledJobsTable as ScheduledJobs

class SqliteEventStore(
    settings: StorageSettings.Sqlite,
    private val objectMapper: ObjectMapper = ObjectMapper()
) : KraftPulseEventStore, AutoCloseable {

    private val database: Database =
        SqliteDatabaseFactory(settings).database

    // ----------------------------------------------------------------- requests

    override fun saveRequest(event: ApplicationInboundHttpRequestEvent) {
        transaction(database) {
            Events.insert {
                it[eventId] = event.metadata().eventId()
                it[timestamp] = event.metadata().timestamp().toString()
                it[applicationName] = event.metadata().applicationName()
                it[traceId] = event.metadata().traceId()
                it[spanId] = event.metadata().spanId()

                it[method] = event.method()?.name ?: HttpMethod.GET.name
                it[path] = event.path()
                it[matchingPattern] = event.matchingPattern()
                it[statusCode] = event.statusCode()
                it[durationMs] = event.durationMs()
                it[durationNanos] = event.durationNanos()
                it[startedAt] = event.startedAt().toString()

                it[controllerClass] = event.controllerClass()
                it[handlerMethod] = event.handlerMethod()

                it[authenticatedUser] = event.authenticatedUser()
                it[rolesJson] = writeJson(event.roles())
                it[clientIp] = event.clientIp()
                it[userAgent] = event.userAgent()

                it[requestContentLength] = event.requestContentLength()
                it[responseContentLength] = event.responseContentLength()
                it[headersJson] = writeJson(event.headers())
                it[queryParamsJson] = writeJson(event.queryParams())

                it[queryCount] = event.queryCount()
                it[queryDurationMs] = event.queryDurationMs()
                it[hasException] = if (event.hasException()) 1 else 0
                it[hasNPlusOne] = if (event.hasNPlusOne()) 1 else 0
            }
        }
    }

    /** Newest requests since [since], capped at 500 rows. */
    override fun recentRequests(since: Instant?, limit: Int): PagedTelemetryResponse<InboundHttpEventSummaryResponse> =
        queryRequests(since, limit.coerceIn(1, 500))

    /** Dashboard aggregation needs far more than the 500-row cap above. */
    override fun requestsSince(since: Instant?, limit: Int): PagedTelemetryResponse<InboundHttpEventSummaryResponse> =
        queryRequests(since, limit.coerceIn(1, MAX_METRICS_ROWS))

    private fun queryRequests(since: Instant?, limit: Int): PagedTelemetryResponse<InboundHttpEventSummaryResponse> =
        transaction(database) {
            val baseQuery = Events.selectAll()

            if (since != null) {
                baseQuery.andWhere { Events.timestamp greaterEq since.toString() }
            }

            val total = baseQuery.count()

            val summaries = baseQuery
                .orderBy(Events.timestamp to SortOrder.DESC)
                .limit(limit)
                .map { toRequestSummary(it) }

            PagedTelemetryResponse.of(summaries, 0, limit, total)
        }

    /** One page for the Requests screen, newest first. Pages are 1-based. */
    override fun recentRequestsPage(
        page: Int,
        size: Int,
        method: String?,
        status: String?,
        search: String?
    ): PagedTelemetryResponse<InboundHttpEventSummaryResponse> {
        val safePage = page.coerceAtLeast(1)
        val safeSize = size.coerceIn(1, 200)
        val offset = (safePage - 1).toLong() * safeSize

        return transaction(database) {
            val query = Events.selectAll()

            method?.takeIf { it.isNotBlank() }?.let { m ->
                query.andWhere { Events.method eq m.uppercase() }
            }
            search?.trim()?.takeIf { it.isNotEmpty() }?.let { s ->
                query.andWhere { Events.path like "%$s%" }
            }
            when (status?.lowercase()) {
                "2xx" -> query.andWhere { (Events.statusCode greaterEq 200) and (Events.statusCode less 300) }
                "3xx" -> query.andWhere { (Events.statusCode greaterEq 300) and (Events.statusCode less 400) }
                "4xx" -> query.andWhere { (Events.statusCode greaterEq 400) and (Events.statusCode less 500) }
                "5xx" -> query.andWhere { Events.statusCode greaterEq 500 }
                "error" -> query.andWhere { (Events.statusCode greaterEq 400) or (Events.hasException eq 1) }
            }

            val total = query.count()

            val summaries = query
                .orderBy(Events.timestamp to SortOrder.DESC)
                .limit(safeSize)
                .offset(offset)
                .map { toRequestSummary(it) }

            PagedTelemetryResponse.of(summaries, safePage, safeSize, total)
        }
    }

    private fun toRequestSummary(row: ResultRow) = InboundHttpEventSummaryResponse(
        row[Events.eventId],
        row[Events.traceId],
        row[Events.spanId],
        parseInstant(row[Events.timestamp]),
        parseMethod(row[Events.method]),
        row[Events.path],
        row[Events.matchingPattern],
        row[Events.statusCode],
        row[Events.durationMs],
        row[Events.controllerClass],
        row[Events.handlerMethod],
        row[Events.authenticatedUser],
        row[Events.queryCount],
        row[Events.queryDurationMs],
        row[Events.hasException] != 0,
        row[Events.hasNPlusOne] != 0
    )

    override fun requestByEventId(
        eventId: String?
    ): Optional<InboundHttpEventDetailResponse> {
        if (eventId.isNullOrBlank()) {
            return Optional.empty()
        }

        return transaction(database) {
            val row = Events
                .selectAll()
                .where { Events.eventId eq eventId }
                .limit(1)
                .firstOrNull()
                ?: return@transaction Optional.empty()

            val traceId = row[Events.traceId]

            // eventId doubles as the request id (see InboundHttpRequestEventBuilder)
            val requestId = row[Events.eventId]

            val exceptionRows = KraftPulseExceptionsTable
                .selectAll()
                .where { KraftPulseExceptionsTable.requestId eq requestId }
                .toList()

            val querySummaries = queriesByRequestId(requestId)
                .map { ApplicationQueryEventSummary.from(it) }

            val outboundCalls = outboundCallsForRequest(requestId)
                .map { OutboundHttpEventDetailResponse.from(it) }

            val exceptionSummaries = exceptionRows.map { exRow ->
                ExceptionSummaryResponse(
                    exRow[KraftPulseExceptionsTable.id],
                    exRow[KraftPulseExceptionsTable.traceId],
                    exRow[KraftPulseExceptionsTable.exceptionType],
                    exRow[KraftPulseExceptionsTable.simpleName],
                    exRow[KraftPulseExceptionsTable.message],
                    exRow[KraftPulseExceptionsTable.originClass],
                    exRow[KraftPulseExceptionsTable.originMethod],
                    exRow[KraftPulseExceptionsTable.lineNumber],
                    exRow[KraftPulseExceptionsTable.httpMethod],
                    exRow[KraftPulseExceptionsTable.requestUri],
                    exRow[KraftPulseExceptionsTable.occurrenceCount],
                    parseInstant(exRow[KraftPulseExceptionsTable.lastSeen])
                )
            }

            val metadata = EventMetadata(
                row[Events.eventId],
                parseInstant(row[Events.timestamp]),
                row[Events.applicationName],
                traceId,
                row[Events.spanId]
            )

            val event = ApplicationInboundHttpRequestEvent(
                metadata,
                parseMethod(row[Events.method]),
                row[Events.path],
                row[Events.matchingPattern],
                row[Events.statusCode],
                row[Events.durationMs],
                row[Events.durationNanos],
                parseInstant(row[Events.startedAt]),
                row[Events.controllerClass],
                row[Events.handlerMethod],
                row[Events.authenticatedUser],
                readStringList(row[Events.rolesJson]),
                row[Events.clientIp],
                row[Events.userAgent],
                row[Events.requestContentLength],
                row[Events.responseContentLength],
                readStringMap(row[Events.headersJson]),
                readStringMap(row[Events.queryParamsJson]),
                row[Events.queryCount],
                row[Events.queryDurationMs],
                row[Events.hasException] != 0,
                row[Events.hasNPlusOne] != 0
            )

            Optional.of(
                InboundHttpEventDetailResponse.fromEvent(
                    event,
                    exceptionSummaries,
                    querySummaries,
                    outboundCalls
                )
            )
        }
    }

    // ------------------------------------------------------------------ queries

    override fun saveQuery(event: ApplicationQueryEvent) {
        saveQueries(listOf(event))
    }

    /** One transaction for the whole batch: much cheaper than one transaction per query. */
    override fun saveQueries(events: List<ApplicationQueryEvent>) {
        if (events.isEmpty()) return

        transaction(database) {
            Queries.batchInsert(events, shouldReturnGeneratedValues = false) { e ->
                this[Queries.id] = e.id()
                this[Queries.requestId] = e.requestId()
                this[Queries.traceId] = e.traceId()
                this[Queries.spanId] = e.spanId()
                this[Queries.parentSpanId] = e.parentSpanId()
                this[Queries.applicationName] = e.applicationName()
                this[Queries.databaseType] = e.databaseType()
                this[Queries.databaseName] = e.databaseName()
                this[Queries.host] = e.host()
                this[Queries.port] = e.port()
                this[Queries.dbUser] = e.dbUser()
                this[Queries.rawQuery] = e.rawQuery()
                this[Queries.normalizedQuery] = e.normalizedQuery()
                this[Queries.operationType] = e.operationType()
                this[Queries.repositoryClass] = e.repositoryClass()
                this[Queries.repositoryMethod] = e.repositoryMethod()
                this[Queries.durationMs] = e.durationMs()
                this[Queries.durationNanos] = e.durationNanos()
                this[Queries.rowsReturned] = e.rowsReturned()
                this[Queries.affectedRows] = e.affectedRows()
                this[Queries.transactionId] = e.transactionId()
                this[Queries.isSlow] = if (e.isSlow()) 1 else 0
                this[Queries.isNPlusOneSuspect] = if (e.isNPlusOneSuspect()) 1 else 0
                this[Queries.errorType] = e.errorType()
                this[Queries.errorMessage] = e.errorMessage()
                this[Queries.startedAt] = e.startedAt().toString()
                this[Queries.startedAtMs] = e.startedAt().toEpochMilli()
            }
        }
    }

    override fun queriesByRequestId(requestId: String?): List<ApplicationQueryEvent> {
        if (requestId.isNullOrBlank()) return emptyList()

        return transaction(database) {
            Queries
                .selectAll()
                .where { Queries.requestId eq requestId }
                .orderBy(Queries.startedAtMs to SortOrder.ASC)
                .map { toQueryEvent(it) }
        }
    }

    /** The slowest normalized queries since [since], aggregated in SQL. */
    override fun slowestQueries(since: Instant?, limit: Int): List<SlowQueryStat> {
        val sinceMs = since?.toEpochMilli() ?: 0L

        return transaction(database) {
            val executions = Queries.id.count()
            val slowest = Queries.durationMs.max()
            val average = Queries.durationMs.avg()

            Queries
                .select(Queries.normalizedQuery, executions, slowest, average)
                .where { Queries.startedAtMs greaterEq sinceMs }
                .groupBy(Queries.normalizedQuery)
                .orderBy(slowest to SortOrder.DESC)
                .limit(limit.coerceIn(1, 100))
                .map { row ->
                    val text = row[Queries.normalizedQuery]

                    // The slowest single execution gives the row its link target and repository location
                    val worst = Queries
                        .select(Queries.id, Queries.repositoryClass, Queries.repositoryMethod)
                        .where { (Queries.normalizedQuery eq text) and (Queries.startedAtMs greaterEq sinceMs) }
                        .orderBy(Queries.durationMs to SortOrder.DESC)
                        .limit(1)
                        .firstOrNull()

                    val repoClass = worst?.get(Queries.repositoryClass)
                    SlowQueryStat(
                        text,
                        repoClass?.let { "$it#${worst.get(Queries.repositoryMethod)}" },
                        row[executions],
                        row[slowest]?.toLong() ?: 0L,
                        row[average]?.toDouble() ?: 0.0,
                        worst?.get(Queries.id)
                    )
                }
        }
    }

    private fun toQueryEvent(row: ResultRow): ApplicationQueryEvent =
        ApplicationQueryEvent(
            row[Queries.id],
            row[Queries.requestId],
            row[Queries.traceId],
            row[Queries.spanId],
            row[Queries.parentSpanId],
            row[Queries.applicationName],
            row[Queries.databaseType],
            row[Queries.databaseName],
            row[Queries.host],
            row[Queries.port],
            row[Queries.dbUser],
            row[Queries.rawQuery],
            row[Queries.normalizedQuery],
            row[Queries.operationType],
            row[Queries.repositoryClass],
            row[Queries.repositoryMethod],
            row[Queries.durationMs],
            row[Queries.durationNanos],
            row[Queries.rowsReturned],
            row[Queries.affectedRows],
            row[Queries.transactionId],
            row[Queries.isSlow] != 0,
            row[Queries.isNPlusOneSuspect] != 0,
            row[Queries.errorType],
            row[Queries.errorMessage],
            parseInstant(row[Queries.startedAt])
        )

    // --------------------------------------------------------------- exceptions

    override fun saveException(event: ApplicationExceptionEvent) {
        transaction(database) {
            // Check if exception fingerprint already exists to handle atomic recurrence counter updates
            val existing = KraftPulseExceptionsTable
                .selectAll()
                .where { KraftPulseExceptionsTable.id eq event.id() }
                .firstOrNull()

            if (existing != null) {
                val currentCount = existing[KraftPulseExceptionsTable.occurrenceCount]
                KraftPulseExceptionsTable.update({ KraftPulseExceptionsTable.id eq event.id() }) {
                    it[lastSeen] = event.lastSeen().toString()
                    it[occurrenceCount] = currentCount + 1
                }
            } else {
                KraftPulseExceptionsTable.insert {
                    it[id] = event.id()
                    it[traceId] = event.traceId()
                    it[requestId] = event.requestId()
                    it[spanId] = event.spanId()
                    it[applicationName] = event.applicationName()
                    it[exceptionType] = event.exceptionType()
                    it[simpleName] = event.simpleName()
                    it[message] = event.message()
                    it[rootCauseType] = event.rootCauseType()
                    it[rootCauseMessage] = event.rootCauseMessage()
                    it[originClass] = event.originClass()
                    it[originMethod] = event.originMethod()
                    it[lineNumber] = event.lineNumber()
                    it[stacktrace] = event.stacktrace()
                    it[httpMethod] = event.httpMethod()
                    it[requestUri] = event.requestUri()
                    it[queryString] = event.queryString()
                    it[handlerName] = event.handlerName()
                    it[clientIp] = event.clientIp()
                    it[headersJson] = writeJson(event.headers())
                    it[linkedQuerySpanId] = event.linkedQuerySpanId()
                    it[firstSeen] = event.firstSeen().toString()
                    it[lastSeen] = event.lastSeen().toString()
                    it[occurrenceCount] = event.occurrenceCount()
                }
            }
        }
    }
    
    /** Stored exceptions last seen since [since], most recently seen first. */
    override fun recentExceptions(since: Instant?, limit: Int): List<ApplicationExceptionEvent> =
        transaction(database) {
            val t = KraftPulseExceptionsTable
            val query = t.selectAll()

            if (since != null) {
                query.andWhere { t.lastSeen greaterEq since.toString() }
            }

            query
                .orderBy(t.lastSeen to SortOrder.DESC)
                .limit(limit.coerceIn(1, 1_000))
                .map { r ->
                    ApplicationExceptionEvent(
                        r[t.id], r[t.requestId], r[t.traceId], r[t.spanId], r[t.applicationName],
                        r[t.exceptionType], r[t.simpleName], r[t.message],
                        r[t.rootCauseType], r[t.rootCauseMessage],
                        r[t.originClass], r[t.originMethod], r[t.lineNumber],
                        "", // stacktrace left out: it is large and list views don't need it
                        r[t.httpMethod], r[t.requestUri], r[t.queryString], r[t.handlerName], r[t.clientIp],
                        readStringMap(r[t.headersJson]!!), r[t.linkedQuerySpanId],
                        parseInstant(r[t.firstSeen]), parseInstant(r[t.lastSeen]), r[t.occurrenceCount]
                    )
                }
        }

    override fun saveLifecycle(event: ApplicationLifecycleEvent) {
        // Implement when the lifecycle event schema and persistence contract are defined.
    }

    // ----------------------------------------------------------------- outbound

    override fun saveOutbound(event: ApplicationOutboundHttpRequestEvent) {
        println("[SqliteEventStore] saving outbound event ${event} to $database")
        saveAll(listOf(event))
    }

    override fun saveAll(events: List<ApplicationOutboundHttpRequestEvent>) {
        if (events.isEmpty()) return

        try {
            transaction(database) {
                val inserted = KraftPulseOutboundHttpCallsTable.batchInsert(
                    events,
                    ignore = false,
                    shouldReturnGeneratedValues = false
                ) { e ->
                    this[KraftPulseOutboundHttpCallsTable.id] = e.id()
                    this[KraftPulseOutboundHttpCallsTable.requestId] = e.requestId()
                    this[KraftPulseOutboundHttpCallsTable.traceId] = e.traceId()
                    this[KraftPulseOutboundHttpCallsTable.spanId] = e.spanId()
                    this[KraftPulseOutboundHttpCallsTable.parentSpanId] = e.parentSpanId()
                    this[KraftPulseOutboundHttpCallsTable.applicationName] = e.applicationName()
                    this[KraftPulseOutboundHttpCallsTable.targetService] = e.targetService()
                    this[KraftPulseOutboundHttpCallsTable.httpMethod] = e.httpMethod()
                    this[KraftPulseOutboundHttpCallsTable.url] = e.url()
                    this[KraftPulseOutboundHttpCallsTable.uriTemplate] = e.uriTemplate()
                    this[KraftPulseOutboundHttpCallsTable.host] = e.host()
                    this[KraftPulseOutboundHttpCallsTable.port] = e.port()
                    this[KraftPulseOutboundHttpCallsTable.statusCode] = e.statusCode()
                    this[KraftPulseOutboundHttpCallsTable.statusText] = e.statusText()
                    this[KraftPulseOutboundHttpCallsTable.durationMs] = e.durationMs()
                    this[KraftPulseOutboundHttpCallsTable.connectionTimeMs] = e.connectionTimeMs()
                    this[KraftPulseOutboundHttpCallsTable.requestHeadersJson] = writeJson(e.requestHeaders())
                    this[KraftPulseOutboundHttpCallsTable.responseHeadersJson] = writeJson(e.responseHeaders())
                    this[KraftPulseOutboundHttpCallsTable.requestBodySize] = e.requestBodySize()
                    this[KraftPulseOutboundHttpCallsTable.responseBodySize] = e.responseBodySize()
                    this[KraftPulseOutboundHttpCallsTable.clientType] = e.clientType()
                    this[KraftPulseOutboundHttpCallsTable.errorType] = e.errorType()
                    this[KraftPulseOutboundHttpCallsTable.errorMessage] = e.errorMessage()
                    this[KraftPulseOutboundHttpCallsTable.isError] = if (e.isError()) 1 else 0
                    this[KraftPulseOutboundHttpCallsTable.startedAt] = e.timestamp().toString()
                    this[KraftPulseOutboundHttpCallsTable.startedAtMs] = e.timestamp().toEpochMilli()
                }
                println("[SqliteEventStore] inserted=${inserted.size} into outbound_http_request_events")
            }
        } catch (e: Exception) {
            println("[SqliteEventStore] FAILED to save ${events.size} outbound event(s): $e")
            e.printStackTrace()
            throw e
        }
    }

    override fun findByRequestId(requestId: String?): List<ApplicationOutboundHttpRequestEvent> {
        if (requestId.isNullOrBlank()) return emptyList()

        return transaction(database) {
            KraftPulseOutboundHttpCallsTable
                .selectAll()
                .where { KraftPulseOutboundHttpCallsTable.requestId eq requestId }
                .orderBy(KraftPulseOutboundHttpCallsTable.startedAtMs to SortOrder.ASC)
                .map { toOutboundEvent(it) }
        }
    }

    override fun findOutboundById(id: String?): Optional<ApplicationOutboundHttpRequestEvent> {
        if (id.isNullOrBlank()) return Optional.empty()

        return transaction(database) {
            Optional.ofNullable(
                KraftPulseOutboundHttpCallsTable
                    .selectAll()
                    .where { KraftPulseOutboundHttpCallsTable.id eq id }
                    .limit(1)
                    .firstOrNull()
                    ?.let { toOutboundEvent(it) }
            )
        }
    }

    override fun recent(limit: Int): List<OutboundHttpEventSummaryResponse> {
        val effectiveLimit = limit.coerceIn(1, 500)

        return transaction(database) {
            KraftPulseOutboundHttpCallsTable
                .selectAll()
                .orderBy(KraftPulseOutboundHttpCallsTable.startedAtMs to SortOrder.DESC)
                .limit(effectiveLimit)
                .map { row ->
                    OutboundHttpEventSummaryResponse(
                        row[KraftPulseOutboundHttpCallsTable.id],
                        row[KraftPulseOutboundHttpCallsTable.requestId],
                        row[KraftPulseOutboundHttpCallsTable.traceId],
                        row[KraftPulseOutboundHttpCallsTable.httpMethod],
                        row[KraftPulseOutboundHttpCallsTable.targetService],
                        row[KraftPulseOutboundHttpCallsTable.host],
                        OutboundHttpEventSummaryResponse.pathOf(
                            row[KraftPulseOutboundHttpCallsTable.uriTemplate]
                                ?: row[KraftPulseOutboundHttpCallsTable.url]
                        ),
                        row[KraftPulseOutboundHttpCallsTable.statusCode],
                        row[KraftPulseOutboundHttpCallsTable.durationMs],
                        row[KraftPulseOutboundHttpCallsTable.isError] != 0,
                        row[KraftPulseOutboundHttpCallsTable.errorType],
                        row[KraftPulseOutboundHttpCallsTable.clientType],
                        Instant.parse(row[KraftPulseOutboundHttpCallsTable.startedAt])
                    )
                }
        }
    }

    private fun toOutboundEvent(row: ResultRow): ApplicationOutboundHttpRequestEvent =
        ApplicationOutboundHttpRequestEvent(
            row[KraftPulseOutboundHttpCallsTable.id],
            row[KraftPulseOutboundHttpCallsTable.requestId],
            row[KraftPulseOutboundHttpCallsTable.traceId],
            row[KraftPulseOutboundHttpCallsTable.spanId],
            row[KraftPulseOutboundHttpCallsTable.parentSpanId],
            row[KraftPulseOutboundHttpCallsTable.applicationName],
            row[KraftPulseOutboundHttpCallsTable.targetService],
            row[KraftPulseOutboundHttpCallsTable.httpMethod],
            row[KraftPulseOutboundHttpCallsTable.url],
            row[KraftPulseOutboundHttpCallsTable.uriTemplate],
            row[KraftPulseOutboundHttpCallsTable.host],
            row[KraftPulseOutboundHttpCallsTable.port],
            row[KraftPulseOutboundHttpCallsTable.statusCode],
            row[KraftPulseOutboundHttpCallsTable.statusText],
            row[KraftPulseOutboundHttpCallsTable.durationMs],
            row[KraftPulseOutboundHttpCallsTable.connectionTimeMs],
            readStringMap(row[KraftPulseOutboundHttpCallsTable.requestHeadersJson]),
            readStringMap(row[KraftPulseOutboundHttpCallsTable.responseHeadersJson]),
            row[KraftPulseOutboundHttpCallsTable.requestBodySize],
            row[KraftPulseOutboundHttpCallsTable.responseBodySize],
            row[KraftPulseOutboundHttpCallsTable.clientType],
            row[KraftPulseOutboundHttpCallsTable.errorType],
            row[KraftPulseOutboundHttpCallsTable.errorMessage],
            Instant.parse(row[KraftPulseOutboundHttpCallsTable.startedAt])
        )

    /** Same as findByRequestId, but capped so one chatty request cannot produce a huge response. */
    private fun outboundCallsForRequest(requestId: String): List<ApplicationOutboundHttpRequestEvent> =
        transaction(database) {
            KraftPulseOutboundHttpCallsTable
                .selectAll()
                .where { KraftPulseOutboundHttpCallsTable.requestId eq requestId }
                .orderBy(KraftPulseOutboundHttpCallsTable.startedAtMs to SortOrder.ASC)
                .limit(MAX_OUTBOUND_PER_REQUEST)
                .map { toOutboundEvent(it) }
        }

    // ----------------------------------------------------------- scheduled jobs

    override fun saveScheduledJob(event: ApplicationJobScheduledJobEvent) {
        try {
            transaction(database) {
                val inserted = ScheduledJobs.batchInsert(
                    listOf(event),
                    ignore = false,
                    shouldReturnGeneratedValues = false
                ) { e ->
                    this[ScheduledJobs.id] = e.id()
                    this[ScheduledJobs.requestId] = e.requestId()
                    this[ScheduledJobs.traceId] = e.traceId()
                    this[ScheduledJobs.spanId] = e.spanId()
                    this[ScheduledJobs.applicationName] = e.applicationName()
                    this[ScheduledJobs.jobName] = e.jobName()
                    this[ScheduledJobs.jobGroup] = e.jobGroup()
                    this[ScheduledJobs.cronExpression] = e.cronExpression()
                    this[ScheduledJobs.executionType] = e.executionType()
                    this[ScheduledJobs.threadName] = e.threadName()
                    this[ScheduledJobs.durationMs] = e.durationMs()
                    this[ScheduledJobs.status] = e.status()
                    this[ScheduledJobs.isError] = if (e.isError()) 1 else 0
                    this[ScheduledJobs.errorType] = e.errorType()
                    this[ScheduledJobs.errorMessage] = e.errorMessage()
                    this[ScheduledJobs.lastSuccessfulRun] = e.lastSuccessfulRun()?.toString()
                    this[ScheduledJobs.startedAt] = e.timestamp().toString()
                    this[ScheduledJobs.startedAtMs] = e.timestamp().toEpochMilli()
                    this[ScheduledJobs.eventTimestamp] = e.timestamp().toString()
                }
                println("[SqliteEventStore] inserted=${inserted.size} into scheduled_job_events")
            }
        } catch (e: Exception) {
            println("[SqliteEventStore] FAILED to save scheduled job event ${event.id()}: $e")
            e.printStackTrace()
            throw e
        }
    }

    /** Newest jobs first. Honors [limit] (the old version ignored it) and reports the real error flag. */
    override fun recentScheduledJobs(limit: Int): List<ScheduledJobSummaryResponse> =
        transaction(database) {
            ScheduledJobs
                .selectAll()
                .orderBy(ScheduledJobs.startedAtMs to SortOrder.DESC)
                .limit(limit.coerceIn(1, MAX_METRICS_ROWS))
                .map { row ->
                    ScheduledJobSummaryResponse(
                        row[ScheduledJobs.id],
                        row[ScheduledJobs.requestId],
                        row[ScheduledJobs.traceId],
                        row[ScheduledJobs.jobName],
                        row[ScheduledJobs.jobGroup],
                        row[ScheduledJobs.executionType],
                        row[ScheduledJobs.cronExpression],
                        row[ScheduledJobs.durationMs],
                        row[ScheduledJobs.status],
                        row[ScheduledJobs.isError] != 0,
                        Instant.parse(row[ScheduledJobs.eventTimestamp])
                    )
                }
        }

    override fun findScheduledJobById(id: String?): Optional<ApplicationJobScheduledJobEvent> {
        if (id.isNullOrBlank()) return Optional.empty()
        return transaction(database) {
            Optional.ofNullable(
                ScheduledJobs
                    .selectAll()
                    .where { ScheduledJobs.id eq id }
                    .limit(1)
                    .firstOrNull()
                    ?.let { toScheduledJobEvent(it) }
            )
        }
    }

    private fun toScheduledJobEvent(row: ResultRow): ApplicationJobScheduledJobEvent =
        ApplicationJobScheduledJobEvent(
            row[ScheduledJobs.id],
            row[ScheduledJobs.requestId],
            row[ScheduledJobs.traceId],
            row[ScheduledJobs.spanId],
            row[ScheduledJobs.applicationName],
            row[ScheduledJobs.jobName],
            row[ScheduledJobs.jobGroup],
            row[ScheduledJobs.cronExpression],
            row[ScheduledJobs.executionType],
            row[ScheduledJobs.threadName],
            row[ScheduledJobs.durationMs],
            row[ScheduledJobs.status],
            row[ScheduledJobs.errorType],
            row[ScheduledJobs.errorMessage],
            row[ScheduledJobs.lastSuccessfulRun]?.let { Instant.parse(it) },
            Instant.parse(row[ScheduledJobs.startedAt])
        )

    // --------------------------------------------------------------- retention

    // NOTE: only scheduled jobs are trimmed. Requests, queries, outbound calls and exceptions are not
    // yet covered, so those tables grow until retention for them is added.
    override fun applyRetention(maxAgeHours: Long, maxEvents: Long) {
        transaction(database) {
            if (maxAgeHours > 0) {
                val cutoff = Instant.now().minus(maxAgeHours, ChronoUnit.HOURS)
                ScheduledJobs.deleteWhere {
                    ScheduledJobs.startedAtMs less cutoff.toEpochMilli()
                }
            }

            if (maxEvents > 0) {
                val jobCap = maxEvents * 20
                val excessJobs = (ScheduledJobs.selectAll().count() - jobCap).coerceAtLeast(0)
                if (excessJobs > 0) {
                    ScheduledJobs
                        .select(ScheduledJobs.id)
                        .orderBy(ScheduledJobs.startedAtMs to SortOrder.ASC)
                        .limit(excessJobs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                        .map { it[ScheduledJobs.id] }
                        .chunked(500)
                        .forEach { chunk ->
                            ScheduledJobs.deleteWhere { ScheduledJobs.id inList chunk }
                        }
                }
            }
        }
    }

    // ------------------------------------------------------------- list screens

    override fun scheduledJobsPage(
        page: Int,
        size: Int,
        status: String?,
        type: String?,
        search: String?
    ): PagedTelemetryResponse<ScheduledJobSummaryResponse> {
        val safePage = page.coerceAtLeast(1)
        val safeSize = size.coerceIn(1, 200)

        return transaction(database) {
            val query = ScheduledJobs.selectAll()

            when (status?.lowercase()) {
                "failed" -> query.andWhere { ScheduledJobs.isError eq 1 }
                "success" -> query.andWhere { ScheduledJobs.isError eq 0 }
            }
            type?.trim()?.takeIf { it.isNotEmpty() }?.let { t ->
                query.andWhere { ScheduledJobs.executionType eq t.uppercase() }
            }
            search?.trim()?.takeIf { it.isNotEmpty() }?.let { s ->
                query.andWhere { ScheduledJobs.jobName like "%$s%" }
            }

            val total = query.count()
            val rows = query
                .orderBy(ScheduledJobs.startedAtMs to SortOrder.DESC)
                .limit(safeSize)
                .offset((safePage - 1).toLong() * safeSize)
                .map { toScheduledJobSummary(it) }

            PagedTelemetryResponse.of(rows, safePage, safeSize, total)
        }
    }

    private fun toScheduledJobSummary(row: ResultRow) = ScheduledJobSummaryResponse(
        row[ScheduledJobs.id],
        row[ScheduledJobs.requestId],
        row[ScheduledJobs.traceId],
        row[ScheduledJobs.jobName],
        row[ScheduledJobs.jobGroup],
        row[ScheduledJobs.executionType],
        row[ScheduledJobs.cronExpression],
        row[ScheduledJobs.durationMs],
        row[ScheduledJobs.status],
        row[ScheduledJobs.isError] != 0,
        Instant.parse(row[ScheduledJobs.eventTimestamp])
    )

    override fun outboundPage(
        page: Int,
        size: Int,
        method: String?,
        status: String?,
        search: String?
    ): PagedTelemetryResponse<OutboundHttpEventSummaryResponse> {
        val safePage = page.coerceAtLeast(1)
        val safeSize = size.coerceIn(1, 200)
        val t = KraftPulseOutboundHttpCallsTable

        return transaction(database) {
            val query = t.selectAll()

            method?.trim()?.takeIf { it.isNotEmpty() }?.let { m ->
                query.andWhere { t.httpMethod eq m.uppercase() }
            }
            when (status?.lowercase()) {
                "2xx" -> query.andWhere { (t.statusCode greaterEq 200) and (t.statusCode less 300) }
                "3xx" -> query.andWhere { (t.statusCode greaterEq 300) and (t.statusCode less 400) }
                "4xx" -> query.andWhere { (t.statusCode greaterEq 400) and (t.statusCode less 500) }
                "5xx" -> query.andWhere { t.statusCode greaterEq 500 }
                "error" -> query.andWhere { t.isError eq 1 }
            }
            search?.trim()?.takeIf { it.isNotEmpty() }?.let { s ->
                val pattern = "%$s%"
                query.andWhere { (t.host like pattern) or (t.url like pattern) or (t.targetService like pattern) }
            }

            val total = query.count()
            val rows = query
                .orderBy(t.startedAtMs to SortOrder.DESC)
                .limit(safeSize)
                .offset((safePage - 1).toLong() * safeSize)
                .map { toOutboundSummary(it) }

            PagedTelemetryResponse.of(rows, safePage, safeSize, total)
        }
    }

    private fun toOutboundSummary(row: ResultRow): OutboundHttpEventSummaryResponse {
        val t = KraftPulseOutboundHttpCallsTable
        return OutboundHttpEventSummaryResponse(
            row[t.id],
            row[t.requestId],
            row[t.traceId],
            row[t.httpMethod],
            row[t.targetService],
            row[t.host],
            OutboundHttpEventSummaryResponse.pathOf(row[t.uriTemplate] ?: row[t.url]),
            row[t.statusCode],
            row[t.durationMs],
            row[t.isError] != 0,
            row[t.errorType],
            row[t.clientType],
            Instant.parse(row[t.startedAt])
        )
    }

    override fun exceptionsPage(
        page: Int,
        size: Int,
        kind: String?,
        sort: String?,
        search: String?
    ): PagedTelemetryResponse<ExceptionSummaryResponse> {
        val safePage = page.coerceAtLeast(1)
        val safeSize = size.coerceIn(1, 200)
        val t = KraftPulseExceptionsTable

        return transaction(database) {
            val query = t.selectAll()

            when (kind?.lowercase()) {
                "job" -> query.andWhere { t.handlerName like "job:%" }
                // LIKE '%' only matches non-null values, and job exceptions have no HTTP method
                "request" -> query.andWhere { t.httpMethod like "%" }
            }
            search?.trim()?.takeIf { it.isNotEmpty() }?.let { s ->
                val pattern = "%$s%"
                query.andWhere { (t.exceptionType like pattern) or (t.message like pattern) or (t.originClass like pattern) }
            }

            val total = query.count()

            if (sort?.lowercase() == "count") {
                query.orderBy(t.occurrenceCount to SortOrder.DESC, t.lastSeen to SortOrder.DESC)
            } else {
                query.orderBy(t.lastSeen to SortOrder.DESC)
            }

            val rows = query
                .limit(safeSize)
                .offset((safePage - 1).toLong() * safeSize)
                .map { exRow ->
                    ExceptionSummaryResponse(
                        exRow[t.id],
                        exRow[t.traceId],
                        exRow[t.exceptionType],
                        exRow[t.simpleName],
                        exRow[t.message],
                        exRow[t.originClass],
                        exRow[t.originMethod],
                        exRow[t.lineNumber],
                        exRow[t.httpMethod],
                        exRow[t.requestUri],
                        exRow[t.occurrenceCount],
                        parseInstant(exRow[t.lastSeen])
                    )
                }

            PagedTelemetryResponse.of(rows, safePage, safeSize, total)
        }
    }

    override fun findExceptionById(id: String?): Optional<ApplicationExceptionEvent> {
        if (id.isNullOrBlank()) return Optional.empty()
        val t = KraftPulseExceptionsTable

        return transaction(database) {
            Optional.ofNullable(
                t.selectAll()
                    .where { t.id eq id }
                    .limit(1)
                    .firstOrNull()
                    ?.let { r ->
                        ApplicationExceptionEvent(
                            r[t.id], r[t.requestId], r[t.traceId], r[t.spanId], r[t.applicationName],
                            r[t.exceptionType], r[t.simpleName], r[t.message],
                            r[t.rootCauseType], r[t.rootCauseMessage],
                            r[t.originClass], r[t.originMethod], r[t.lineNumber],
                            r[t.stacktrace],
                            r[t.httpMethod], r[t.requestUri], r[t.queryString], r[t.handlerName], r[t.clientIp],
                            readStringMap(r[t.headersJson]!!), r[t.linkedQuerySpanId],
                            parseInstant(r[t.firstSeen]), parseInstant(r[t.lastSeen]), r[t.occurrenceCount]
                        )
                    }
            )
        }
    }

    override fun queriesPage(
        page: Int,
        size: Int,
        operation: String?,
        flag: String?,
        search: String?
    ): PagedTelemetryResponse<ApplicationQueryEventSummary> {
        val safePage = page.coerceAtLeast(1)
        val safeSize = size.coerceIn(1, 200)

        return transaction(database) {
            val query = Queries.selectAll()

            operation?.trim()?.takeIf { it.isNotEmpty() }?.let { op ->
                query.andWhere { Queries.operationType eq op.uppercase() }
            }
            when (flag?.lowercase()) {
                "slow" -> query.andWhere { Queries.isSlow eq 1 }
                "nplus1" -> query.andWhere { Queries.isNPlusOneSuspect eq 1 }
                // LIKE '%' only matches non-null values, i.e. queries that recorded an error type
                "error" -> query.andWhere { Queries.errorType like "%" }
            }
            search?.trim()?.takeIf { it.isNotEmpty() }?.let { s ->
                query.andWhere { Queries.normalizedQuery like "%$s%" }
            }

            val total = query.count()
            val rows = query
                .orderBy(Queries.startedAtMs to SortOrder.DESC)
                .limit(safeSize)
                .offset((safePage - 1).toLong() * safeSize)
                .map { ApplicationQueryEventSummary.from(toQueryEvent(it)) }

            PagedTelemetryResponse.of(rows, safePage, safeSize, total)
        }
    }

    override fun findQueryById(id: String?): Optional<ApplicationQueryEvent> {
        if (id.isNullOrBlank()) return Optional.empty()

        return transaction(database) {
            Optional.ofNullable(
                Queries.selectAll()
                    .where { Queries.id eq id }
                    .limit(1)
                    .firstOrNull()
                    ?.let { toQueryEvent(it) }
            )
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun writeJson(value: Any): String =
        objectMapper.writeValueAsString(value)

    private fun readStringList(json: String): List<String> =
        objectMapper.readValue(
            json,
            object : TypeReference<List<String>>() {}
        )

    private fun readStringMap(json: String): Map<String, String> =
        objectMapper.readValue(
            json,
            object : TypeReference<Map<String, String>>() {}
        )

    private fun parseInstant(value: String): Instant =
        Instant.parse(value)

    private fun parseMethod(value: String): HttpMethod =
        runCatching { HttpMethod.valueOf(value) }
            .getOrElse { HttpMethod.GET }

    private companion object {
        const val MAX_OUTBOUND_PER_REQUEST = 200
        const val MAX_METRICS_ROWS = 100_000
    }

    override fun close() {
        // Exposed manages JDBC connections through its transaction/connection layer.
        // Do not close a shared Database configuration here.
    }
}