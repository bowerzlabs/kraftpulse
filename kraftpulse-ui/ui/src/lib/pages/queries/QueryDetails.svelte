<script lang="ts">
    import { onDestroy } from 'svelte'
    import { getQueryDetails, type QueryEventDetail } from '../../api/kraftpulse'

    /** Filled in by svelte-spa-router for the route /queries/:id */
    export let params: { id?: string } = {}

    /** Where "Back to queries" goes. */
    const BACK_HREF = '#/queries'

    let query: QueryEventDetail | null = null
    let loading = true
    let error: string | null = null
    let requestedId: string | undefined
    let formatted = true
    let copiedKey: string | null = null
    let copyTimer: ReturnType<typeof setTimeout> | undefined

    // Reload when the route changes to a different query.
    $: if (params?.id && params.id !== requestedId) {
        requestedId = params.id
        load(params.id)
    }

    $: location = query ? describeLocation(query) : null
    $: target = query ? describeTarget(query) : null
    $: shownSql = query ? (formatted ? formatSql(query.rawQuery) : query.rawQuery) : ''
    $: showNormalized = !!query && !!query.normalizedQuery && query.normalizedQuery !== query.rawQuery
    $: identifiers = query
        ? [
              { key: 'id', label: 'Query id', value: query.id },
              { key: 'trace', label: 'Trace id', value: query.traceId },
              { key: 'span', label: 'Span id', value: query.spanId },
              { key: 'parent', label: 'Parent span id', value: query.parentSpanId },
              { key: 'tx', label: 'Transaction id', value: query.transactionId }
          ].filter((item): item is { key: string; label: string; value: string } => !!item.value)
        : []

    async function load(id: string) {
        loading = true
        error = null
        query = null
        try {
            const result = await getQueryDetails(id)
            if (id === requestedId) query = result // ignore a slow answer for a query we have already left
        } catch (e) {
            if (id === requestedId) error = e instanceof Error ? e.message : 'Failed to load this query'
        } finally {
            if (id === requestedId) loading = false
        }
    }

    async function copy(key: string, value: string) {
        try {
            await navigator.clipboard.writeText(value)
            copiedKey = key
            clearTimeout(copyTimer)
            copyTimer = setTimeout(() => (copiedKey = null), 1500)
        } catch {
            // The clipboard is unavailable outside secure contexts, so there is nothing useful to show.
        }
    }

    onDestroy(() => clearTimeout(copyTimer))

    // ---------------------------------------------------------------- formatting

    function formatDuration(ms: number, nanos: number): string {
        if (ms < 1 && nanos > 0) {
            return nanos < 1_000_000 ? `${(nanos / 1000).toFixed(1)} µs` : `${(nanos / 1_000_000).toFixed(2)} ms`
        }
        if (ms < 1000) return `${Math.round(ms)} ms`
        if (ms < 60_000) return `${(ms / 1000).toFixed(2)} s`
        return `${Math.floor(ms / 60_000)} min ${Math.round((ms % 60_000) / 1000)} s`
    }

    function formatDateTime(value: string | null): string {
        return value ? new Date(value).toLocaleString() : '-'
    }

    function formatCount(value: number): string {
        return value < 0 ? '-' : value.toLocaleString()
    }

    function simpleName(className: string): string {
        return className.split('.').pop() ?? className
    }

    function describeLocation(q: QueryEventDetail): string {
        if (q.repositoryClass && q.repositoryMethod) return `${simpleName(q.repositoryClass)}#${q.repositoryMethod}`
        if (q.repositoryClass) return simpleName(q.repositoryClass)
        return q.repositoryMethod ?? 'Query'
    }

    function describeTarget(q: QueryEventDetail): string {
        const place = q.host ? `${q.host}${q.port > 0 ? `:${q.port}` : ''}` : ''
        if (q.databaseName && place) return `${q.databaseName} on ${place}`
        return q.databaseName ?? (place || '-')
    }

    // Line breaks before the main clauses. Text inside single quotes is left alone.
    const BREAK_BEFORE =
        /\s+(FROM|WHERE|GROUP BY|ORDER BY|HAVING|LIMIT|OFFSET|LEFT JOIN|RIGHT JOIN|INNER JOIN|CROSS JOIN|JOIN|UNION|VALUES|SET|RETURNING)\b/gi
    const INDENT_BEFORE = /\s+(AND|OR)\b/gi

    function formatSql(sql: string): string {
        return sql
            .split(/('(?:''|[^'])*')/)
            .map((part, index) =>
                index % 2 === 1 ? part : part.replace(BREAK_BEFORE, '\n$1').replace(INDENT_BEFORE, '\n  $1')
            )
            .join('')
            .trim()
    }
</script>

<svelte:head>
    <title>{query ? location : 'Query'} - KraftPulse</title>
</svelte:head>

<div class="mx-auto w-full min-w-0 max-w-[1200px] space-y-6 p-4 sm:p-6 md:p-8">
    <nav class="flex flex-wrap items-center gap-x-5 gap-y-2" aria-label="Breadcrumb">
        <a href={BACK_HREF} class="kp-link">Back to queries</a>
        {#if query?.requestId}
            <a href={`#/requests/${encodeURIComponent(query.requestId)}`} class="kp-link">View the request</a>
        {/if}
    </nav>

    {#if loading}
        <div class="flex flex-col items-center justify-center gap-3 py-24" role="status">
            <div class="h-8 w-8 animate-spin rounded-full border-2 border-border-strong border-t-brand-primary"></div>
            <p class="font-mono text-xs text-text-faint">Loading query...</p>
        </div>

    {:else if error}
        <div class="kp-card border-danger/40 p-5 sm:p-6" role="alert">
            <h1 class="text-base font-semibold text-danger">Could not load this query</h1>
            <p class="mt-1 text-sm text-text-muted">{error}</p>
            <a href={BACK_HREF} class="kp-btn mt-4">Back to queries</a>
        </div>

    {:else if query}

        <!-- Header: what it was, whether it was a problem, how long it took -->
        <header class="kp-card flex flex-col gap-4 p-4 sm:flex-row sm:items-start sm:justify-between sm:p-6">
            <div class="min-w-0 space-y-3">
                <div class="flex flex-wrap items-center gap-2">
                    <span class="kp-chip kp-chip-neutral">{query.operationType}</span>
                    <span class="kp-chip kp-chip-info">{query.databaseType}</span>
                    {#if query.isSlow}<span class="kp-chip kp-chip-warning">SLOW</span>{/if}
                    {#if query.isNPlusOneSuspect}<span class="kp-chip kp-chip-warning">N+1 SUSPECT</span>{/if}
                    {#if query.isError}<span class="kp-chip kp-chip-danger">ERROR</span>{/if}
                </div>
                <h1 class="break-all font-mono text-lg font-semibold text-text-strong sm:text-xl" title={query.repositoryClass ?? ''}>
                    {location}
                </h1>
                <p class="text-sm text-text-muted">{target}</p>
            </div>
            <div class="shrink-0 border-t border-border-subtle pt-3 sm:border-t-0 sm:pt-0 sm:text-right">
                <p class="font-mono text-3xl font-semibold text-brand-text">{formatDuration(query.durationMs, query.durationNanos)}</p>
                <p class="kp-eyebrow mt-1">Duration</p>
            </div>
        </header>

        <!-- Why it was flagged -->
        {#if query.isSlow || query.isNPlusOneSuspect}
            <section class="kp-card space-y-3 border-warning/40 p-4 sm:p-6" aria-labelledby="flags-heading">
                <h2 id="flags-heading" class="kp-eyebrow !text-warning">Why this was flagged</h2>
                {#if query.isSlow}
                    <p class="text-sm text-text-main">
                        <span class="font-semibold text-text-strong">Slow.</span>
                        It ran longer than your slow query threshold
                        (<code class="font-mono text-xs">kraftpulse.slow-query-threshold-ms</code>, 500 ms unless you changed it).
                    </p>
                {/if}
                {#if query.isNPlusOneSuspect}
                    <p class="text-sm text-text-main">
                        <span class="font-semibold text-text-strong">N+1 suspect.</span>
                        The same statement repeated within one request more often than your threshold
                        (<code class="font-mono text-xs">kraftpulse.n-plus-one-threshold</code>, 10 unless you changed it).
                        This usually means a loop is running one query per item. Look for a lazy association being read inside it,
                        or a repository call made once per row.
                    </p>
                {/if}
            </section>
        {/if}

        <!-- Failure -->
        {#if query.isError}
            <section class="kp-card space-y-3 border-danger/40 p-4 sm:p-6" aria-labelledby="failure-heading">
                <h2 id="failure-heading" class="kp-eyebrow !text-danger">What went wrong</h2>
                <p class="break-all font-mono text-sm font-semibold text-danger">{query.errorType ?? 'Unknown error'}</p>
                {#if query.errorMessage}
                    <pre class="kp-code whitespace-pre-wrap break-words text-text-main">{query.errorMessage}</pre>
                {:else}
                    <p class="text-sm text-text-muted">No error message was recorded.</p>
                {/if}
            </section>
        {/if}

        <!-- SQL -->
        <section class="kp-card p-4 sm:p-6" aria-labelledby="sql-heading">
            <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
                <h2 id="sql-heading" class="text-sm font-semibold text-text-strong">SQL</h2>
                <div class="flex items-center gap-2">
                    <button type="button" class="kp-btn" aria-pressed={formatted} on:click={() => (formatted = !formatted)}>
                        {formatted ? 'Show as captured' : 'Format'}
                    </button>
                    <button type="button" class="kp-btn" on:click={() => copy('raw', query?.rawQuery ?? '')}>
                        {copiedKey === 'raw' ? 'Copied' : 'Copy'}
                    </button>
                </div>
            </div>
            <pre class="kp-code whitespace-pre-wrap break-words text-text-main">{shownSql}</pre>

            {#if showNormalized}
                <div class="mt-6">
                    <div class="mb-2 flex flex-wrap items-center justify-between gap-3">
                        <div>
                            <h3 class="text-sm font-semibold text-text-strong">Normalized</h3>
                            <p class="text-xs text-text-faint">Values replaced with placeholders. This is the text repeats are grouped by.</p>
                        </div>
                        <button type="button" class="kp-btn" on:click={() => copy('normalized', query?.normalizedQuery ?? '')}>
                            {copiedKey === 'normalized' ? 'Copied' : 'Copy'}
                        </button>
                    </div>
                    <pre class="kp-code whitespace-pre-wrap break-words text-text-muted">{query.normalizedQuery}</pre>
                </div>
            {/if}
        </section>

        <div class="grid gap-6 lg:grid-cols-2">

            <!-- Execution -->
            <section class="kp-card p-4 sm:p-6" aria-labelledby="execution-heading">
                <h2 id="execution-heading" class="mb-4 text-sm font-semibold text-text-strong">Execution</h2>
                <dl class="kp-dl">
                    <dt>Started</dt>
                    <dd>{formatDateTime(query.startedAt)}</dd>

                    <dt>Duration</dt>
                    <dd class="font-mono text-xs">{formatDuration(query.durationMs, query.durationNanos)}</dd>

                    <dt>Rows returned</dt>
                    <dd class="font-mono text-xs">{formatCount(query.rowsReturned)}</dd>

                    <dt>Rows affected</dt>
                    <dd class="font-mono text-xs">{formatCount(query.affectedRows)}</dd>

                    <dt>Operation</dt>
                    <dd>{query.operationType}</dd>

                    <dt>User</dt>
                    <dd class="font-mono text-xs">{query.dbUser ?? '-'}</dd>
                </dl>
            </section>

            <!-- Where it came from -->
            <section class="kp-card p-4 sm:p-6" aria-labelledby="origin-heading">
                <h2 id="origin-heading" class="mb-4 text-sm font-semibold text-text-strong">Where it came from</h2>
                <dl class="kp-dl">
                    <dt>Repository</dt>
                    <dd class="break-all font-mono text-xs">{query.repositoryClass ?? '-'}</dd>

                    <dt>Method</dt>
                    <dd class="break-all font-mono text-xs">{query.repositoryMethod ?? '-'}</dd>

                    <dt>Database</dt>
                    <dd>{query.databaseType}{query.databaseName ? `, ${query.databaseName}` : ''}</dd>

                    <dt>Server</dt>
                    <dd class="font-mono text-xs">{query.host ? `${query.host}${query.port > 0 ? `:${query.port}` : ''}` : '-'}</dd>

                    <dt>Transaction</dt>
                    <dd class="break-all font-mono text-xs">{query.transactionId ?? 'None'}</dd>

                    <dt>Application</dt>
                    <dd>{query.applicationName}</dd>
                </dl>
            </section>
        </div>

        <!-- Identifiers -->
        <section class="kp-card p-4 sm:p-6" aria-labelledby="ids-heading">
            <h2 id="ids-heading" class="mb-4 text-sm font-semibold text-text-strong">Identifiers</h2>
            <div class="space-y-2">
                {#each identifiers as item (item.key)}
                    <div class="kp-row flex flex-wrap items-center justify-between gap-3 p-3">
                        <div class="min-w-0">
                            <p class="kp-eyebrow">{item.label}</p>
                            <p class="mt-1 break-all font-mono text-xs text-text-main">{item.value}</p>
                        </div>
                        <button
                            type="button"
                            class="kp-btn"
                            on:click={() => copy(item.key, item.value)}
                            aria-label={`Copy ${item.label.toLowerCase()}`}
                        >
                            {copiedKey === item.key ? 'Copied' : 'Copy'}
                        </button>
                    </div>
                {/each}
            </div>
        </section>

    {/if}
</div>