import { apiFetch } from './client'



// The page metadata field names depend on PagedTelemetryResponse; the page reads the common spellings.
export interface PagedResponse<T> {
    content: T[]
    page?: number
    size?: number
    totalElements?: number
    total?: number
    totalItems?: number
    totalPages?: number
}

export interface RequestsQuery {
    page: number
    size: number
    method?: string
    status?: string // '2xx' | '3xx' | '4xx' | '5xx' | 'error'
    search?: string
}

export function getRequests(
    q: Partial<RequestsQuery> = {}
): Promise<PagedResponse<RequestSummary>> {
    const page = Number.isFinite(q.page) && (q.page ?? 0) >= 1 ? Math.floor(q.page!) : 1
    const size = Number.isFinite(q.size) && (q.size ?? 0) >= 1 ? Math.floor(q.size!) : 20

    const params = new URLSearchParams({
        page: String(page),
        size: String(size)
    })
    if (q.method) params.set('method', q.method)
    if (q.status) params.set('status', q.status)
    if (q.search) params.set('search', q.search)

    return apiFetch<PagedResponse<RequestSummary>>(`/requests?${params}`)
}

// export function getScheduledJobs(limit = 50): Promise<ScheduledJobSummary[]> {
//     return apiFetch<ScheduledJobSummary[]>(`/jobs?limit=${encodeURIComponent(limit)}`)
// }

export interface EndpointStat {
    path: string
    averageDurationMs: number
}

export interface RequestSummary {
    eventId: string
    traceId: string
    spanId: string
    timestamp: string
    method: string
    path: string
    matchingPattern: string
    statusCode: number | null
    durationMs: number
    controllerClass: string | null
    handlerMethod: string | null
    authenticatedUser: string | null
    queryCount: number
    queryDurationMs: number
    hasException: boolean
    hasNPlusOne: boolean
}

export interface OverviewResponse {
    totalRequestsLastHour: number
    totalRequestsLast24h: number
    errorRatePercent: number
    averageResponseTimeMs: number
    recentExceptionCount: number
    recentRequests: RequestSummary[]
    recentExceptions: ExceptionSummary[]
    recentScheduledJobs: ScheduledJobSummary[]
}

export interface ExceptionSummary {
    id: string
    traceId: string
    exceptionType: string
    simpleName: string
    message: string
    originClass: string
    originMethod: string
    lineNumber: number
    httpMethod: string
    requestUri: string
    occurrenceCount: number
    lastSeen: string
}

export interface RequestDetailsResponse {
    traceId: string
    spanId: string | null

    method: string | null
    path: string | null
    route: string | null
    statusCode: number | null
    durationMs: number
    startedAt: string | null
    completedAt: string | null

    client: ClientInfo | null
    security: SecurityInfo | null
    controller: ControllerInfo | null

    waterfall: WaterfallNode[]

    database: DatabaseSummary
    queries: QueryEventSummary[]
    outboundCalls: OutboundCallDetail[]
    scheduledJobs?: ScheduledJobSummary[]
    exceptions?: ExceptionSummary[]

    error: RequestErrorResponse | null

    performance: PerformanceSummary

    attributes: Record<string, string>
}

export function getOverview(): Promise<OverviewResponse> {
    console.log("getting overview")
    return apiFetch<OverviewResponse>('/overview')
}


// ─────────────────────────────────────────────
// Query telemetry (summary + full detail)
// ─────────────────────────────────────────────

export interface QueryEventSummary {
    id: string
    traceId: string
    applicationName: string
    databaseType: string
    operationType: string
    repositoryClass: string | null
    repositoryMethod: string | null
    normalizedQuery: string
    durationMs: number
    isSlow: boolean
    isNPlusOneSuspect: boolean
    isError: boolean
    startedAt: string
}

export interface QueryEventDetail {
    id: string
    traceId: string
    spanId: string | null
    parentSpanId: string | null
    applicationName: string
    databaseType: string
    databaseName: string | null
    host: string | null
    port: number
    dbUser: string | null
    rawQuery: string
    normalizedQuery: string
    operationType: string
    repositoryClass: string | null
    repositoryMethod: string | null
    durationMs: number
    durationNanos: number
    rowsReturned: number
    affectedRows: number
    transactionId: string | null
    isSlow: boolean
    isNPlusOneSuspect: boolean
    isError: boolean
    errorType: string | null
    errorMessage: string | null
    startedAt: string
}

export function getQueryDetails(queryId: string): Promise<QueryEventDetail> {
    return apiFetch<QueryEventDetail>(
        `/queries/${encodeURIComponent(queryId)}`
    )
}


// ─────────────────────────────────────────────
// Request details
// ─────────────────────────────────────────────

export type SpanType =
    | 'HTTP'
    | 'SECURITY'
    | 'CONTROLLER'
    | 'SERVICE'
    | 'TRANSACTION'
    | 'REPOSITORY'
    | 'DATABASE'
    | 'CACHE'
    | 'OUTBOUND'
    | 'SCHEDULED_JOB'
    | 'UNKNOWN'

export interface RequestDetailsResponse {
    traceId: string
    spanId: string | null

    method: string | null
    path: string | null
    route: string | null
    statusCode: number | null
    durationMs: number
    startedAt: string | null
    completedAt: string | null

    client: ClientInfo | null
    security: SecurityInfo | null
    controller: ControllerInfo | null

    waterfall: WaterfallNode[]

    database: DatabaseSummary
    queries: QueryEventSummary[]
    outboundCalls: OutboundCallDetail[]
    exceptions?: ExceptionSummary[]

    error: RequestErrorResponse | null

    performance: PerformanceSummary

    attributes: Record<string, string>
}

export interface ClientInfo {
    ip: string | null
    userAgent: string | null
    host: string | null
    scheme: string | null
}

export interface SecurityInfo {
    authenticated: boolean
    principal: string | null
    authorities: string[]
    authenticationType: string | null
}

export interface ControllerInfo {
    className: string | null
    methodName: string | null
}

export interface WaterfallNode {
    spanId: string
    parentSpanId: string | null
    type: SpanType
    name: string
    durationMs: number
    startOffsetMs: number
    attributes: Record<string, string>
    children: WaterfallNode[]
}

export interface DatabaseSummary {
    queryCount: number
    totalDurationMs: number
    slowQueryCount: number
    queries: DatabaseQueryResponse[]
}

export interface DatabaseQueryResponse {
    spanId: string | null
    query: string
    normalizedQuery: string | null
    durationMs: number
    slow: boolean
    rowsReturned: number | null
    repositoryClass: string | null
    repositoryMethod: string | null
    transactionId: string | null
}

export interface OutboundCallDetail {
    id: string
    requestId: string | null
    traceId: string
    spanId: string
    parentSpanId: string | null
    applicationName: string
    targetService: string | null
    httpMethod: string
    url: string
    uriTemplate: string | null
    host: string
    port: number
    /** -1 when the call failed before a response arrived. */
    statusCode: number
    statusText: string | null
    error: boolean
    durationMs: number
    /** -1 when unavailable (always, for interceptor-based capture). */
    connectionTimeMs: number
    requestHeaders: Record<string, string>
    responseHeaders: Record<string, string>
    /** -1 when unknown. */
    requestBodySize: number
    responseBodySize: number
    clientType: string | null
    errorType: string | null
    errorMessage: string | null
    timestamp: string
}

export interface ScheduledJobSummary{
    id: string,
    requestId: string | null
    traceId: string
    jobName: string
    jobGroup: string
    executionType: string
    cronExpression: string
    durationMs: number
    status: string
    error: boolean
    timestamp: string
}

export interface RequestErrorResponse {
    type: string | null
    message: string | null
    stacktrace: string | null
    originClass: string | null
    originMethod: string | null
    occurrenceCount: number
    firstSeen: string | null
    lastSeen: string | null
}

export interface PerformanceSummary {
    totalDurationMs: number
    databaseDurationMs: number
    outboundDurationMs: number
    cacheDurationMs: number
    applicationDurationMs: number
    criticalPathDurationMs: number
    criticalPath: string[]
    slow: boolean
}

export function getRequestDetails(
    traceId: string
): Promise<RequestDetailsResponse> {
    return apiFetch<RequestDetailsResponse>(
        `/requests/${encodeURIComponent(traceId)}`
    )
}

export interface ApplicationDetails {
    appName: string
    appVersion: string
    jvmVersion: string
    jvmVendor: string
    springBootVersion: string
    osName: string
    osArch: string
    activeProfiles: string[]
    kraftPulseVersion: string
    maxMemoryMb: number
    totalMemoryMb: number
    freeMemoryMb: number
}

export function getAppDetails(): Promise<ApplicationDetails> {
    return apiFetch<ApplicationDetails>('/app/details')
}

export function getOutboundDetails(
    outboundId: string
): Promise<OutboundCallDetail> {
    return apiFetch<OutboundCallDetail>(
        `/outbound/${encodeURIComponent(outboundId)}`
    )
}

export type RangeKey = '1h' | '6h' | '24h' | '7d' | '14d' | '30d'

export interface DurationBucket { ts: string; avg: number; p95: number }
export interface DurationSummary { minMs: number; maxMs: number; avgMs: number; p95Ms: number }

export interface SlowRoute {
    id: string
    method: string
    route: string
    handler: string | null
    count: number
    slowestMs: number
    avgMs: number
}

export interface SlowQuery {
    query: string
    location: string | null
    count: number
    slowestMs: number
    avgMs: number
    id: string | null // slowest execution, for linking to #/queries/:id
}

export interface ExceptionRow {
    kind: 'request' | 'job'
    title: string
    location: string | null
    count: number
    latest: string | null
    refId: string | null // traceId for requests, job event id for jobs
}

export interface DashboardMetrics {
    from: string // ISO timestamps of the window
    to: string
    requests: { ts: string; ok: number; clientError: number; serverError: number }[] // ok = 1/2/3XX
    requestDuration: DurationBucket[]
    requestDurationSummary: DurationSummary
    exceptions: { ts: string; handled: number; unhandled: number }[]
    affectedUsers: number
    jobs: { ts: string; processed: number; failed: number; released: number }[]
    jobDuration: DurationBucket[]
    jobDurationSummary: DurationSummary
    slowRoutes: SlowRoute[]
    slowQueries: SlowQuery[]
    topExceptions: ExceptionRow[]
}

export function getDashboardMetrics(range: RangeKey): Promise<DashboardMetrics> {
    return apiFetch<DashboardMetrics>(`/metrics?range=${range}`)
}

// types
export interface ExceptionSummary {
    id: string
    traceId: string
    exceptionType: string
    simpleName: string
    message: string
    originClass: string
    originMethod: string
    lineNumber: number
    httpMethod: string
    requestUri: string
    occurrenceCount: number
    lastSeen: string // ISO
}

export interface ExceptionsQuery {
    page?: number
    size?: number
    /** 'request' | 'job' — matches controller KINDS */
    kind?: string
    /** 'recent' | 'count' — matches controller SORTS */
    sort?: string
    search?: string
}

// export function getExceptions(
//     q: ExceptionsQuery = {}
// ): Promise<PagedResponse<ExceptionSummary>> {
//     const page = Number.isFinite(q.page) && (q.page ?? 0) >= 1 ? Math.floor(q.page!) : 1
//     const size = Number.isFinite(q.size) && (q.size ?? 0) >= 1 ? Math.floor(q.size!) : 20
//
//     const params = new URLSearchParams({
//         page: String(page),
//         size: String(size)
//     })
//     if (q.kind) params.set('kind', q.kind)
//     if (q.sort) params.set('sort', q.sort)
//     if (q.search) params.set('search', q.search)
//
//     return apiFetch<PagedResponse<ExceptionSummary>>(`/exceptions?${params}`)
// }

export interface EventMetadata {
    eventId?: string
    timestamp?: string
    applicationName?: string | null
    traceId?: string | null
    spanId?: string | null
}

export interface ExceptionDetailResponse {
    metadata: EventMetadata | null
    exceptionType: string
    simpleName: string
    message: string | null
    rootCauseType: string | null
    rootCauseMessage: string | null
    originClass: string | null
    originMethod: string | null
    lineNumber: number
    stacktrace: string | null
    httpMethod: string | null
    requestUri: string | null
    queryString: string | null
    handlerName: string | null
    clientIp: string | null
    headers: Record<string, string> | null
    linkedQuerySpanId: string | null
    firstSeen: string | null
    lastSeen: string | null
    occurrenceCount: number
}

export function getExceptionDetails(id: string): Promise<ExceptionDetailResponse> {
    return apiFetch<ExceptionDetailResponse>(
        `/exceptions/${encodeURIComponent(id)}`
    )
}

// Add to the bottom of src/lib/api/kraftpulse.ts (after the getRequests block).
// PagedResponse, apiFetch, ScheduledJobSummary, ExceptionSummary and QueryEventSummary are already defined there.

export interface OutboundSummary {
    id: string
    requestId: string | null
    traceId: string
    httpMethod: string
    targetService: string | null
    host: string
    path: string
    statusCode: number // -1 when the call failed before a response arrived
    durationMs: number
    // The Java component may serialize as either name
    error?: boolean
    isError?: boolean
    errorType: string | null
    clientType: string | null
    timestamp: string
}

const qs = (params: Record<string, string | number | undefined>) => {
    const out = new URLSearchParams()
    for (const [key, value] of Object.entries(params)) {
        if (value !== undefined && value !== '') out.set(key, String(value))
    }
    return out.toString()
}

export const getScheduledJobs = (q: { page: number; size: number; status?: string; type?: string; search?: string }) =>
    apiFetch<PagedResponse<ScheduledJobSummary>>(`/scheduled?${qs(q)}`)

export const getOutboundCalls = (q: { page: number; size: number; method?: string; status?: string; search?: string }) =>
    apiFetch<PagedResponse<OutboundSummary>>(`/outbound?${qs(q)}`)

export const getExceptions = (q: { page: number; size: number; kind?: string; sort?: string; search?: string }) =>
    apiFetch<PagedResponse<ExceptionSummary>>(`/exceptions?${qs(q)}`)

export const getQueries = (q: { page: number; size: number; operation?: string; flag?: string; search?: string }) =>
    apiFetch<PagedResponse<QueryEventSummary>>(`/queries?${qs(q)}`)

// The exception detail endpoint returns the stored event as-is (flat fields, with the stack trace).
export interface ExceptionEventDetail {
    id: string
    requestId: string | null // equals the request's eventId, so it links to #/requests/:eventId
    traceId: string | null
    spanId: string | null
    applicationName: string | null
    exceptionType: string
    simpleName: string
    message: string | null
    rootCauseType: string | null
    rootCauseMessage: string | null
    originClass: string | null
    originMethod: string | null
    lineNumber: number
    stacktrace: string | null
    httpMethod: string | null
    requestUri: string | null
    queryString: string | null
    handlerName: string | null // "job:Class#method" for exceptions thrown inside a job
    clientIp: string | null
    headers: Record<string, string>
    linkedQuerySpanId: string | null
    firstSeen: string | null
    lastSeen: string | null
    occurrenceCount: number
}

export const getExceptionEvent = (id: string) =>
    apiFetch<ExceptionEventDetail>(`/exceptions/${encodeURIComponent(id)}`)


// =============================================================================
// Paste into src/lib/api/kraftpulse.ts (apiFetch is already imported there)
// =============================================================================

/** Mirrors ScheduledJobDetailResponse. Instants arrive as ISO strings. */
export interface ScheduledJobDetail {
    id: string
    traceId: string
    spanId: string
    applicationName: string
    jobName: string
    jobGroup: string | null
    cronExpression: string | null
    /** Scheduled, async, runner or tracked. */
    executionType: string
    threadName: string | null
    durationMs: number
    /** "success" or "failed". */
    status: string
    error: boolean
    errorType: string | null
    errorMessage: string | null
    lastSuccessfulRun: string | null
    timestamp: string
}

export function getScheduledJobDetails(id: string): Promise<ScheduledJobDetail> {
    return apiFetch<ScheduledJobDetail>(`/scheduled/${encodeURIComponent(id)}`)
}

export interface SlowQueryStat {
    /** Normalized SQL, used as the grouping key. */
    query: string
    /** "Repository#method", or null. */
    location: string | null
    count: number
    slowestMs: number
    avgMs: number
    /** Link target: #/queries/{slowestId} */
    slowestId: string
}