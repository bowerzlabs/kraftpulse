<script lang="ts">
    import { location } from 'svelte-spa-router'
    import { AlertTriangle, ArrowLeft, Check, Copy, X } from 'lucide-svelte'
    import {
        getQueryDetails,
        getRequestDetails,
        type QueryEventDetail,
        type QueryEventSummary,
        type RequestDetailsResponse,
        type WaterfallNode
    } from '../../api/kraftpulse'
    import PageShell from '../../components/PageShell.svelte'
    import SegmentedControl from '../../components/SegmentedControl.svelte'
    import { ago, enc, methodCls, ms, statusCls } from '../../api/format'

    // svelte-spa-router passes route params; the last path segment is the fallback
    export let params: { traceId?: string; id?: string } = {}

    const QUERY_PAGE = 25
    const SPAN_BAR: Record<string, string> = {
        HTTP: 'bg-span-http',
        CONTROLLER: 'bg-span-app',
        SERVICE: 'bg-span-app',
        DATABASE: 'bg-span-db',
        REPOSITORY: 'bg-span-db',
        OUTBOUND: 'bg-span-outbound',
        CACHE: 'bg-span-cache',
        SECURITY: 'bg-danger'
    }

    let request: RequestDetailsResponse | null = null
    let loading = true
    let error: string | null = null
    let seq = 0

    let queryFilter = ''
    let showAllQueries = false
    let selectedQueryId: string | null = null
    let selectedQueryDetail: QueryEventDetail | null = null
    let queryDetailLoading = false
    let queryDetailError: string | null = null
    let copied: string | null = null

    $: id = params?.traceId ?? params?.id ?? $location.split('/').pop() ?? ''
    $: load(id)

    // Latest request wins, so quickly moving between traces can't show a stale one
    async function load(requestId: string) {
        const mine = ++seq
        request = null
        loading = true
        error = null
        queryFilter = ''
        showAllQueries = false
        closeQueryInspector()
        try {
            const next = await getRequestDetails(requestId)
            if (mine === seq) request = next
        } catch (e) {
            if (mine === seq) error = e instanceof Error ? e.message : 'Failed to load request trace details'
        } finally {
            if (mine === seq) loading = false
        }
    }

    async function inspectQuery(query: QueryEventSummary) {
        selectedQueryId = query.id
        selectedQueryDetail = null
        queryDetailError = null
        queryDetailLoading = true
        try {
            const detail = await getQueryDetails(query.id)
            if (selectedQueryId === query.id) selectedQueryDetail = detail
        } catch (e) {
            if (selectedQueryId === query.id) queryDetailError = e instanceof Error ? e.message : 'Failed to load query details'
        } finally {
            if (selectedQueryId === query.id) queryDetailLoading = false
        }
    }

    function closeQueryInspector() {
        selectedQueryId = null
        selectedQueryDetail = null
        queryDetailError = null
        queryDetailLoading = false
    }

    async function copy(text: string | null | undefined, key: string) {
        if (!text) return
        try {
            await navigator.clipboard.writeText(text)
            copied = key
            setTimeout(() => { if (copied === key) copied = null }, 1500)
        } catch {
            copied = null
        }
    }

    // ---------------------------------------------------------------- derived data

    $: queries = (request?.queries ?? []) as QueryEventSummary[]
    $: outbound = request?.outboundCalls ?? []
    $: exceptions = request?.exceptions ?? []
    $: perf = request?.performance
    $: total = Math.max(1, perf?.totalDurationMs || request?.durationMs || 1)
    $: startMs = request?.startedAt ? new Date(request.startedAt).getTime() : NaN

    $: counts = {
        all: queries.length,
        slow: queries.filter((q) => q.isSlow).length,
        nplus1: queries.filter((q) => q.isNPlusOneSuspect).length,
        error: queries.filter((q) => q.isError).length
    }
    $: filterOptions = [
        { value: '', label: `All ${counts.all}` },
        { value: 'slow', label: `Slow ${counts.slow}` },
        { value: 'nplus1', label: `N+1 ${counts.nplus1}` },
        { value: 'error', label: `Errors ${counts.error}` }
    ]
    $: filteredQueries = queries.filter((q) =>
        queryFilter === 'slow' ? q.isSlow
        : queryFilter === 'nplus1' ? q.isNPlusOneSuspect
        : queryFilter === 'error' ? q.isError
        : true
    )
    $: visibleQueries = showAllQueries ? filteredQueries : filteredQueries.slice(0, QUERY_PAGE)

    // How often each statement ran, so repeated queries stand out
    $: repeats = queries.reduce((m, q) => m.set(q.normalizedQuery, (m.get(q.normalizedQuery) ?? 0) + 1), new Map<string, number>())

    type Row = { node: WaterfallNode; depth: number }
    const flatten = (nodes: WaterfallNode[], depth = 0): Row[] =>
        nodes.flatMap((n) => [{ node: n, depth }, ...flatten(n.children ?? [], depth + 1)])
    $: rows = flatten(request?.waterfall ?? []).sort((a, b) => a.node.startOffsetMs - b.node.startOffsetMs)

    const offsetOf = (iso: string | null | undefined, start: number): number | null => {
        if (!iso || !Number.isFinite(start)) return null
        const t = new Date(iso).getTime()
        return Number.isFinite(t) ? Math.max(0, t - start) : null
    }
    $: dbBars = queries.map((q) => ({ q, off: offsetOf(q.startedAt, startMs) })).filter((b) => b.off !== null)

    $: segments = perf
        ? [
              { label: 'Application', ms: perf.applicationDurationMs, cls: 'bg-span-app' },
              { label: 'Database', ms: perf.databaseDurationMs, cls: 'bg-span-db' },
              { label: 'Outbound', ms: perf.outboundDurationMs, cls: 'bg-span-outbound' },
              { label: 'Cache', ms: perf.cacheDurationMs, cls: 'bg-span-cache' }
          ].filter((s) => s.ms > 0)
        : []
    $: segTotal = Math.max(total, segments.reduce((a, s) => a + s.ms, 0))

    // ---------------------------------------------------------------- helpers

    const barStyle = (offMs: number, durMs: number, totalMs: number) => {
        const left = Math.min(99.5, Math.max(0, (offMs / totalMs) * 100))
        const width = Math.max(0.5, Math.min(100 - left, (durMs / totalMs) * 100))
        return `left:${left}%;width:${width}%`
    }
    const dbBarCls = (q: QueryEventSummary) =>
        q.isError ? 'bg-danger' : q.isSlow ? 'bg-warning' : q.isNPlusOneSuspect ? 'bg-danger/70' : 'bg-span-db'
    const shortRepo = (q: QueryEventSummary) =>
        q.repositoryClass ? `${q.repositoryClass.split('.').pop()}#${q.repositoryMethod ?? '?'}` : (q.repositoryMethod ?? 'Query')
    const pctOf = (v: number) => `${Math.round((v / segTotal) * 100)}%`
    const when = (iso: string | null) => (iso ? new Date(iso).toLocaleString() : '—')
    const rowGrid = 'grid grid-cols-1 sm:grid-cols-[minmax(0,240px)_minmax(0,1fr)_72px] items-center gap-x-4 gap-y-1'
</script>

<svelte:window on:keydown={(e) => e.key === 'Escape' && closeQueryInspector()} />

<PageShell title="Request" meta={request ? `${request.method ?? ''} ${request.statusCode ?? ''}`.trim() : ''}>
    <a href="#/requests" class="kp-link inline-flex items-center gap-1.5 self-start"><ArrowLeft class="h-4 w-4" />Requests</a>

    {#if loading}
        <div class="flex flex-col items-center justify-center space-y-3 py-24">
            <div class="h-8 w-8 animate-spin rounded-full border-2 border-brand-primary/20 border-t-brand-primary"></div>
            <p class="font-mono text-xs text-text-faint">Retrieving trace timeline…</p>
        </div>
    {:else if error}
        <div class="rounded-sm border border-danger/40 bg-danger/10 p-6">
            <h3 class="text-lg font-semibold text-danger">Couldn't load this request</h3>
            <p class="mt-1 text-sm text-text-muted">{error}</p>
            <button type="button" class="kp-btn mt-4" on:click={() => load(id)}>Try again</button>
        </div>
    {:else if request}
        <!-- Summary -->
        <section class="kp-card p-5 sm:p-6">
            <div class="flex flex-wrap items-center gap-2">
                {#if request.method}
                    <span class="rounded-sm px-1.5 py-0.5 font-mono text-[11px] font-bold {methodCls(request.method)}">{request.method}</span>
                {/if}
                <span class="rounded-sm border px-1.5 py-0.5 font-mono text-[11px] font-bold {statusCls(request.statusCode)}">{request.statusCode ?? '—'}</span>
                {#if request.performance.slow}<span class="kp-chip kp-chip-warning">SLOW</span>{/if}
                {#if counts.nplus1 > 0}<span class="kp-chip kp-chip-warning">N+1</span>{/if}
                {#if exceptions.length > 0}<span class="kp-chip kp-chip-danger">{exceptions.length} EXCEPTION{exceptions.length === 1 ? '' : 'S'}</span>{/if}
            </div>

            <h1 class="mt-3 break-all font-mono text-xl font-semibold text-text-strong sm:text-2xl">{request.path ?? '/'}</h1>
            {#if request.route && request.route !== request.path}
                <p class="mt-1 break-all font-mono text-xs text-text-faint">{request.route}</p>
            {/if}

            <dl class="mt-5 grid grid-cols-2 gap-px overflow-hidden rounded-sm bg-border-subtle lg:grid-cols-5">
                <div class="bg-bg-surface p-4">
                    <dt class="kp-eyebrow">Duration</dt>
                    <dd class="mt-1 font-mono text-xl font-semibold text-brand-text">{ms(request.durationMs)}</dd>
                </div>
                <div class="bg-bg-surface p-4">
                    <dt class="kp-eyebrow">Database</dt>
                    <dd class="mt-1 font-mono text-base text-text-strong">{request.database.queryCount} <span class="text-sm text-text-muted">· {ms(request.database.totalDurationMs)}</span></dd>
                </div>
                <div class="bg-bg-surface p-4">
                    <dt class="kp-eyebrow">Outbound</dt>
                    <dd class="mt-1 font-mono text-base text-text-strong">{outbound.length} <span class="text-sm text-text-muted">· {ms(request.performance.outboundDurationMs)}</span></dd>
                </div>
                <div class="bg-bg-surface p-4">
                    <dt class="kp-eyebrow">Exceptions</dt>
                    <dd class="mt-1 font-mono text-base {exceptions.length ? 'text-danger' : 'text-text-strong'}">{exceptions.length}</dd>
                </div>
                <div class="col-span-2 bg-bg-surface p-4 lg:col-span-1">
                    <dt class="kp-eyebrow">Started</dt>
                    <dd class="mt-1 text-sm text-text-main" title={when(request.startedAt)}>{request.startedAt ? ago(request.startedAt) : '—'}</dd>
                    <dd class="font-mono text-[11px] text-text-faint">{request.startedAt ? new Date(request.startedAt).toLocaleTimeString() : ''}</dd>
                </div>
            </dl>
        </section>

        <!-- Exceptions, first because they usually explain why you're here -->
        {#if exceptions.length > 0}
            <section class="rounded-sm border border-danger/40 bg-danger/5">
                <header class="flex items-center gap-2 border-b border-danger/20 px-5 py-3">
                    <AlertTriangle class="h-4 w-4 text-danger" />
                    <h2 class="text-sm font-semibold text-danger">{exceptions.length} {exceptions.length === 1 ? 'exception' : 'exceptions'} during this request</h2>
                </header>
                <div class="space-y-1.5 p-3">
                    {#each exceptions as ex (ex.id)}
                        <a href={`#/exceptions/${enc(ex.id)}`} class="kp-row flex flex-wrap items-center justify-between gap-3 px-4 py-3">
                            <div class="min-w-0">
                                <p class="truncate font-mono text-sm font-semibold text-danger" title={ex.exceptionType}>{ex.simpleName}</p>
                                <p class="truncate text-xs text-text-muted">{ex.message ?? 'No detail message.'}</p>
                                <p class="truncate font-mono text-[11px] text-text-faint">{ex.originClass}#{ex.originMethod}{ex.lineNumber >= 0 ? `:${ex.lineNumber}` : ''}</p>
                            </div>
                            <span class="kp-chip kp-chip-neutral shrink-0">{ex.occurrenceCount}× seen</span>
                        </a>
                    {/each}
                </div>
            </section>
        {/if}

        <div class="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_340px]">
            <!-- ======================= Main column ======================= -->
            <div class="min-w-0 space-y-5">

                <!-- Waterfall -->
                <section class="kp-card p-5">
                    <h2 class="kp-eyebrow">Waterfall</h2>
                    <p class="mt-1 text-sm text-text-muted">When each part of the request ran. Click a database bar to inspect the query.</p>

                    {#if rows.length === 0 && dbBars.length === 0}
                        <p class="py-8 text-center font-mono text-xs text-text-faint">No execution spans recorded for this trace.</p>
                    {:else}
                        <div class="mt-5">
                            <!-- time axis -->
                            <div class="{rowGrid} hidden pb-2 sm:grid">
                                <span></span>
                                <div class="relative h-4 font-mono text-[10px] text-text-faint">
                                    {#each [0, 25, 50, 75, 100] as t}
                                        <span class="absolute {t === 0 ? '' : t === 100 ? '-translate-x-full' : '-translate-x-1/2'}" style="left:{t}%">{ms((total * t) / 100)}</span>
                                    {/each}
                                </div>
                                <span></span>
                            </div>

                            <div class="space-y-2">
                                {#each rows as r, i}
                                    <div class={rowGrid}>
                                        <div class="flex min-w-0 items-center gap-2" style="padding-left:{r.depth * 12}px">
                                            <span class="kp-chip kp-chip-neutral shrink-0">{r.node.type}</span>
                                            <span class="truncate font-mono text-xs text-text-main" title={r.node.name}>{r.node.name}</span>
                                        </div>
                                        <div class="relative h-5 overflow-hidden rounded-sm bg-bg-inset">
                                            {#each [25, 50, 75] as g}<span class="absolute top-0 h-full border-l border-border-subtle" style="left:{g}%"></span>{/each}
                                            <span
                                                class="absolute top-0.5 h-4 rounded-[2px] opacity-90 {SPAN_BAR[r.node.type] ?? 'bg-text-faint'}"
                                                style={barStyle(r.node.startOffsetMs, r.node.durationMs, total)}
                                            ></span>
                                        </div>
                                        <span class="text-left font-mono text-xs text-text-muted sm:text-right">{ms(r.node.durationMs)}</span>
                                    </div>

                                    {#if i === 0 && dbBars.length > 0}
                                        <div class={rowGrid}>
                                            <div class="flex min-w-0 items-center gap-2">
                                                <span class="kp-chip kp-chip-neutral shrink-0">DATABASE</span>
                                                <span class="truncate font-mono text-xs text-text-main">{queries.length} {queries.length === 1 ? 'query' : 'queries'}</span>
                                            </div>
                                            <div class="relative h-5 overflow-hidden rounded-sm bg-bg-inset">
                                                {#each [25, 50, 75] as g}<span class="absolute top-0 h-full border-l border-border-subtle" style="left:{g}%"></span>{/each}
                                                {#each dbBars as b}
                                                    <button
                                                        type="button"
                                                        class="absolute top-0.5 h-4 rounded-[2px] opacity-90 hover:opacity-100 hover:ring-1 hover:ring-text-strong {dbBarCls(b.q)}"
                                                        style={barStyle(b.off ?? 0, b.q.durationMs, total)}
                                                        title={`${b.q.operationType} · ${ms(b.q.durationMs)}\n${b.q.normalizedQuery.slice(0, 140)}`}
                                                        aria-label={`Inspect ${b.q.operationType} query, ${ms(b.q.durationMs)}`}
                                                        on:click={() => inspectQuery(b.q)}
                                                    ></button>
                                                {/each}
                                            </div>
                                            <span class="text-left font-mono text-xs text-text-muted sm:text-right">{ms(request.database.totalDurationMs)}</span>
                                        </div>
                                    {/if}
                                {/each}
                            </div>

                            {#if dbBars.length > 0}
                                <p class="mt-4 flex flex-wrap items-center gap-x-4 gap-y-1 font-mono text-[11px] text-text-faint">
                                    <span class="inline-flex items-center gap-1.5"><span class="h-2 w-2 rounded-[2px] bg-span-db"></span>Query</span>
                                    <span class="inline-flex items-center gap-1.5"><span class="h-2 w-2 rounded-[2px] bg-warning"></span>Slow</span>
                                    <span class="inline-flex items-center gap-1.5"><span class="h-2 w-2 rounded-[2px] bg-danger/70"></span>N+1 suspect</span>
                                    <span class="inline-flex items-center gap-1.5"><span class="h-2 w-2 rounded-[2px] bg-danger"></span>Error</span>
                                </p>
                            {/if}
                        </div>
                    {/if}
                </section>

                <!-- Where the time went -->
                <section class="kp-card p-5">
                    <h2 class="kp-eyebrow">Where the time went</h2>

                    {#if segments.length === 0}
                        <p class="mt-3 text-sm text-text-faint">No breakdown available.</p>
                    {:else}
                        <div class="mt-4 flex h-3 overflow-hidden rounded-sm bg-bg-inset" role="img" aria-label="Time breakdown">
                            {#each segments as s}
                                <span class="{s.cls} h-full" style="width:{(s.ms / segTotal) * 100}%" title="{s.label}: {ms(s.ms)}"></span>
                            {/each}
                        </div>
                        <dl class="mt-4 grid grid-cols-2 gap-4 sm:grid-cols-4">
                            {#each segments as s}
                                <div>
                                    <dt class="flex items-center gap-1.5 text-xs text-text-muted"><span class="h-2 w-2 rounded-[2px] {s.cls}"></span>{s.label}</dt>
                                    <dd class="mt-1 font-mono text-base text-text-strong">{ms(s.ms)} <span class="text-xs text-text-faint">{pctOf(s.ms)}</span></dd>
                                </div>
                            {/each}
                        </dl>
                    {/if}

                    {#if request.performance.criticalPath.length > 0}
                        <div class="mt-5 border-t border-border-subtle pt-4">
                            <p class="kp-eyebrow mb-2">Critical path · {ms(request.performance.criticalPathDurationMs)}</p>
                            <div class="flex flex-wrap items-center gap-2">
                                {#each request.performance.criticalPath as item, index}
                                    <span class="kp-chip kp-chip-neutral">{item}</span>
                                    {#if index < request.performance.criticalPath.length - 1}<span class="text-text-faint">→</span>{/if}
                                {/each}
                            </div>
                        </div>
                    {/if}
                </section>

                <!-- Database -->
                <section class="kp-card">
                    <header class="flex flex-wrap items-center justify-between gap-3 p-5 pb-3">
                        <div>
                            <h2 class="kp-eyebrow">Database</h2>
                            <p class="mt-1 text-sm text-text-muted">
                                {Math.max(request.database.queryCount, queries.length)} queries · {ms(request.database.totalDurationMs)} in the database
                            </p>
                        </div>
                        {#if queries.length > 0}
                            <SegmentedControl options={filterOptions} value={queryFilter} label="Query filter" on:change={(e) => { queryFilter = e.detail; showAllQueries = false }} />
                        {/if}
                    </header>

                    {#if counts.nplus1 > 0}
                        <div class="mx-5 mb-3 flex items-start gap-2 rounded-sm border border-warning/40 bg-warning/10 p-3 text-sm text-text-main">
                            <AlertTriangle class="mt-0.5 h-4 w-4 shrink-0 text-warning" />
                            <p>{counts.nplus1} {counts.nplus1 === 1 ? 'query was' : 'queries were'} flagged as a possible N+1: the same statement ran repeatedly inside a loop. Consider a join fetch or a batch query.</p>
                        </div>
                    {/if}

                    {#if queries.length === 0}
                        <p class="p-8 text-center font-mono text-xs text-text-faint">No database queries executed during this request.</p>
                    {:else if filteredQueries.length === 0}
                        <p class="p-8 text-center font-mono text-xs text-text-faint">No queries match this filter.</p>
                    {:else}
                        <div class="space-y-1.5 p-3 pt-0">
                            {#each visibleQueries as query (query.id)}
                                <button
                                    type="button"
                                    class="kp-row block w-full p-4 text-left {selectedQueryId === query.id ? 'bg-bg-hover' : ''}"
                                    on:click={() => inspectQuery(query)}
                                >
                                    <div class="flex flex-wrap items-center justify-between gap-2">
                                        <div class="flex min-w-0 flex-wrap items-center gap-1.5">
                                            <span class="kp-chip kp-chip-neutral">{query.operationType}</span>
                                            {#if query.isSlow}<span class="kp-chip kp-chip-warning">SLOW</span>{/if}
                                            {#if query.isNPlusOneSuspect}<span class="kp-chip kp-chip-warning">N+1</span>{/if}
                                            {#if query.isError}<span class="kp-chip kp-chip-danger">ERROR</span>{/if}
                                            {#if (repeats.get(query.normalizedQuery) ?? 0) > 1}
                                                <span class="kp-chip kp-chip-info" title="This statement ran several times in this request">×{repeats.get(query.normalizedQuery)}</span>
                                            {/if}
                                            <span class="truncate font-mono text-xs text-brand-text">{shortRepo(query)}</span>
                                        </div>
                                        <span class="font-mono text-xs font-semibold {query.isSlow ? 'text-warning' : 'text-text-main'}">{ms(query.durationMs)}</span>
                                    </div>
                                    <p class="mt-2 line-clamp-2 break-all font-mono text-xs text-text-muted">{query.normalizedQuery}</p>
                                </button>
                            {/each}
                        </div>

                        {#if filteredQueries.length > QUERY_PAGE}
                            <div class="border-t border-border-subtle px-5 py-3">
                                <button type="button" class="kp-btn" on:click={() => (showAllQueries = !showAllQueries)}>
                                    {showAllQueries ? `Show first ${QUERY_PAGE}` : `Show all ${filteredQueries.length}`}
                                </button>
                            </div>
                        {/if}
                    {/if}
                </section>

                <!-- Outbound -->
                <section class="kp-card">
                    <header class="p-5 pb-3">
                        <h2 class="kp-eyebrow">Outgoing requests</h2>
                        <p class="mt-1 text-sm text-text-muted">{outbound.length} external {outbound.length === 1 ? 'call' : 'calls'} recorded</p>
                    </header>

                    {#if outbound.length === 0}
                        <p class="p-8 pt-4 text-center font-mono text-xs text-text-faint">No outbound calls made.</p>
                    {:else}
                        <div class="space-y-1.5 p-3 pt-0">
                            {#each outbound as call (call.id)}
                                <a href={`#/outbound/${enc(call.id)}`} class="kp-row flex flex-wrap items-center justify-between gap-3 px-4 py-3">
                                    <div class="flex min-w-0 items-center gap-2">
                                        <span class="rounded-sm px-1.5 py-0.5 font-mono text-[11px] font-bold {methodCls(call.httpMethod)}">{call.httpMethod}</span>
                                        <div class="min-w-0">
                                            <p class="truncate font-mono text-sm text-text-main" title={call.url}>{call.uriTemplate ?? call.url}</p>
                                            <p class="truncate font-mono text-xs {call.error ? 'text-danger' : 'text-text-faint'}">
                                                {call.error && call.errorMessage ? call.errorMessage : call.host}
                                            </p>
                                        </div>
                                    </div>
                                    <div class="flex shrink-0 items-center gap-3">
                                        <span class="rounded-sm border px-1.5 py-0.5 font-mono text-[11px] font-bold {call.statusCode < 0 ? 'border-danger/60 bg-danger/10 text-danger' : statusCls(call.statusCode)}">
                                            {call.statusCode < 0 ? 'ERR' : call.statusCode}
                                        </span>
                                        <span class="font-mono text-xs font-semibold text-text-main">{ms(call.durationMs)}</span>
                                    </div>
                                </a>
                            {/each}
                        </div>
                    {/if}
                </section>
            </div>

            <!-- ======================= Context column ======================= -->
            <aside class="min-w-0 space-y-5">
                <section class="kp-card p-5">
                    <h2 class="kp-eyebrow mb-4">Identifiers</h2>
                    <dl class="kp-dl">
                        <dt>Trace</dt>
                        <dd class="flex items-start gap-2 font-mono text-xs">
                            <span class="min-w-0 break-all">{request.traceId}</span>
                            <button type="button" class="kp-btn !h-6 shrink-0 !px-1.5" aria-label="Copy trace ID" on:click={() => copy(request?.traceId, 'trace')}>
                                {#if copied === 'trace'}<Check class="h-3 w-3" />{:else}<Copy class="h-3 w-3" />{/if}
                            </button>
                        </dd>
                        <dt>Span</dt>
                        <dd class="break-all font-mono text-xs">{request.spanId ?? '—'}</dd>
                        <dt>Started</dt>
                        <dd class="text-xs">{when(request.startedAt)}</dd>
                        <dt>Finished</dt>
                        <dd class="text-xs">{when(request.completedAt)}</dd>
                    </dl>
                </section>

                <section class="kp-card p-5">
                    <h2 class="kp-eyebrow mb-4">Handler</h2>
                    <dl class="kp-dl">
                        <dt>Class</dt>
                        <dd class="break-all font-mono text-xs text-span-app">{request.controller?.className ?? '—'}</dd>
                        <dt>Method</dt>
                        <dd class="font-mono text-xs">{request.controller?.methodName ?? '—'}</dd>
                    </dl>
                </section>

                <section class="kp-card p-5">
                    <h2 class="kp-eyebrow mb-4">Security</h2>
                    <dl class="kp-dl">
                        <dt>Status</dt>
                        <dd>
                            <span class="kp-chip {request.security?.authenticated ? 'kp-chip-success' : 'kp-chip-neutral'}">
                                {request.security?.authenticated ? 'AUTHENTICATED' : 'ANONYMOUS'}
                            </span>
                        </dd>
                        <dt>Principal</dt>
                        <dd class="break-all font-mono text-xs">{request.security?.principal ?? '—'}</dd>
                        <dt>Method</dt>
                        <dd class="text-xs">{request.security?.authenticationType ?? '—'}</dd>
                        {#if request.security?.authorities?.length}
                            <dt>Roles</dt>
                            <dd class="flex flex-wrap gap-1">
                                {#each request.security.authorities as role}<span class="kp-chip kp-chip-neutral">{role}</span>{/each}
                            </dd>
                        {/if}
                    </dl>
                </section>

                <section class="kp-card p-5">
                    <h2 class="kp-eyebrow mb-4">Client</h2>
                    <dl class="kp-dl">
                        <dt>IP</dt>
                        <dd class="font-mono text-xs">{request.client?.ip ?? '—'}</dd>
                        <dt>Host</dt>
                        <dd class="break-all font-mono text-xs">{request.client?.host ?? '—'}</dd>
                        <dt>Agent</dt>
                        <dd class="break-all text-xs text-text-muted">{request.client?.userAgent ?? '—'}</dd>
                    </dl>
                </section>
            </aside>
        </div>
    {/if}
</PageShell>

<!-- Query inspector -->
{#if selectedQueryId}
    <button type="button" class="fixed inset-0 z-40 cursor-default bg-overlay" aria-label="Close query details" on:click={closeQueryInspector}></button>

    <aside class="fixed inset-y-0 right-0 z-50 flex w-full max-w-2xl flex-col border-l border-border-strong bg-bg-chrome shadow-2xl" role="dialog" aria-modal="true" aria-label="Query details">
        <header class="flex items-start justify-between gap-3 border-b border-border-subtle p-5">
            <div class="min-w-0">
                <h3 class="text-base font-semibold text-text-strong">Query execution</h3>
                <p class="mt-0.5 truncate font-mono text-xs text-text-faint">{selectedQueryId}</p>
            </div>
            <button type="button" class="kp-btn" aria-label="Close" on:click={closeQueryInspector}><X class="h-4 w-4" /></button>
        </header>

        <div class="flex-1 space-y-5 overflow-y-auto p-5">
            {#if queryDetailLoading}
                <p class="py-10 text-center font-mono text-xs text-text-muted">Loading query details…</p>
            {:else if queryDetailError}
                <div class="rounded-sm border border-danger/40 bg-danger/10 p-4 font-mono text-xs text-danger">{queryDetailError}</div>
            {:else if selectedQueryDetail}
                <div class="flex flex-wrap items-center gap-1.5">
                    <span class="kp-chip kp-chip-neutral">{selectedQueryDetail.operationType}</span>
                    {#if selectedQueryDetail.isSlow}<span class="kp-chip kp-chip-warning">SLOW</span>{/if}
                    {#if selectedQueryDetail.isNPlusOneSuspect}<span class="kp-chip kp-chip-warning">N+1</span>{/if}
                    {#if selectedQueryDetail.isError}<span class="kp-chip kp-chip-danger">ERROR</span>{/if}
                </div>

                <dl class="grid grid-cols-2 gap-px overflow-hidden rounded-sm bg-border-subtle sm:grid-cols-4">
                    <div class="bg-bg-surface p-3">
                        <dt class="kp-eyebrow">Duration</dt>
                        <dd class="mt-1 font-mono text-sm font-semibold text-brand-text">{ms(selectedQueryDetail.durationMs)}</dd>
                    </div>
                    <div class="bg-bg-surface p-3">
                        <dt class="kp-eyebrow">Rows / affected</dt>
                        <dd class="mt-1 font-mono text-sm text-text-strong">{selectedQueryDetail.rowsReturned} / {selectedQueryDetail.affectedRows}</dd>
                    </div>
                    <div class="bg-bg-surface p-3">
                        <dt class="kp-eyebrow">Database</dt>
                        <dd class="mt-1 truncate font-mono text-sm text-text-strong">{selectedQueryDetail.databaseName ?? '—'}</dd>
                    </div>
                    <div class="bg-bg-surface p-3">
                        <dt class="kp-eyebrow">Target</dt>
                        <dd class="mt-1 truncate font-mono text-sm text-text-strong">{selectedQueryDetail.host}:{selectedQueryDetail.port}</dd>
                    </div>
                </dl>

                <dl class="kp-dl">
                    <dt>Repository</dt>
                    <dd class="break-all font-mono text-xs text-span-app">{selectedQueryDetail.repositoryClass ?? '—'}</dd>
                    <dt>Method</dt>
                    <dd class="font-mono text-xs">{selectedQueryDetail.repositoryMethod ?? '—'}</dd>
                    <dt>Transaction</dt>
                    <dd class="break-all font-mono text-xs">{selectedQueryDetail.transactionId ?? '—'}</dd>
                    <dt>Span</dt>
                    <dd class="break-all font-mono text-xs">{selectedQueryDetail.spanId ?? '—'}</dd>
                    <dt>Started</dt>
                    <dd class="text-xs">{when(selectedQueryDetail.startedAt)}</dd>
                </dl>

                <div>
                    <div class="mb-2 flex items-center justify-between">
                        <h4 class="kp-eyebrow">Raw SQL</h4>
                        <button type="button" class="kp-btn" on:click={() => copy(selectedQueryDetail?.rawQuery, 'sql')}>
                            {#if copied === 'sql'}<Check class="h-3.5 w-3.5" />Copied{:else}<Copy class="h-3.5 w-3.5" />Copy{/if}
                        </button>
                    </div>
                    <pre class="kp-code whitespace-pre-wrap break-all text-text-main">{selectedQueryDetail.rawQuery}</pre>
                </div>

                {#if selectedQueryDetail.normalizedQuery && selectedQueryDetail.normalizedQuery !== selectedQueryDetail.rawQuery}
                    <div>
                        <h4 class="kp-eyebrow mb-2">Normalized SQL</h4>
                        <pre class="kp-code whitespace-pre-wrap break-all text-text-muted">{selectedQueryDetail.normalizedQuery}</pre>
                    </div>
                {/if}

                {#if selectedQueryDetail.errorMessage}
                    <div class="space-y-1 rounded-sm border border-danger/40 bg-danger/10 p-4 font-mono text-xs">
                        <p class="font-semibold text-danger">{selectedQueryDetail.errorType ?? 'Query error'}</p>
                        <p class="text-text-main">{selectedQueryDetail.errorMessage}</p>
                    </div>
                {/if}
            {/if}
        </div>
    </aside>
{/if}