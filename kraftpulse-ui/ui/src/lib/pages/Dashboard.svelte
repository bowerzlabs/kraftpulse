<script lang="ts">
    import { onMount } from 'svelte'
    import { LayoutGrid, Monitor, Gauge, Globe, Database, AlertTriangle, ChevronDown, Cpu, Layers } from 'lucide-svelte'
    import { getDashboardMetrics, type DashboardMetrics, type RangeKey } from '../api/kraftpulse'
    import ChartCard from '../components/ChartCard.svelte'
    import BarChart from '../components/BarChart.svelte'
    import AreaChart from '../components/AreaChart.svelte'
    import ListCard from '../components/ListCard.svelte'
    import BackToSite from '../components/BackToSite.svelte'
    import ResourceCard from '../components/ResourceCard.svelte'
    import CacheCard from '../components/CacheCard.svelte'
    import { chart } from '../api/theme'
    import { apiBase } from '../api/paths'

    const RANGES: RangeKey[] = ['1h', '6h', '24h', '7d', '14d', '30d']
    const REFRESH_MS = 15000

    const { neutral: GRAY, amber: AMBER, red: RED, orange: ORANGE, green: GREEN } = chart

    let range: RangeKey = '6h'
    let tz: 'local' | 'utc' = 'local'
    let clock: '12h' | '24h' = '12h'
    let metrics: DashboardMetrics | null = null
    let error: string | null = null
    let loading = true
    let seq = 0

    // Modules: the default instance plus one entry per started KraftPulse module
    type ModuleInfo = { name: string; basePackage: string }
    let modules: ModuleInfo[] = []
    let currentModule = 'default'

    // Optional feature: if this fails, the dashboard still works on the default module
    async function loadModules() {
        try {
            const res = await fetch(`${apiBase}/modules`)
            if (!res.ok) return
            const data = await res.json()
            modules = data.modules ?? []
            currentModule = data.current
        } catch { /* ignore */ }
    }

    async function switchModule(name: string) {
        if (name === currentModule) return
        try {
            const res = await fetch(`${apiBase}/modules/select?module=${encodeURIComponent(name)}`)
            if (!res.ok) throw new Error()
            location.reload() // every page re-reads with the new cookie, and the #/route is kept
        } catch {
            error = 'Could not switch module'
        }
    }

    // Latest request wins, so a slow response for an old range can't overwrite a newer one
    async function load() {
        const mine = ++seq
        try {
            const next = await getDashboardMetrics(range)
            if (mine === seq) { metrics = next; error = null }
        } catch (e) {
            if (mine === seq) error = e instanceof Error ? e.message : 'Failed to load metrics'
        } finally {
            if (mine === seq) loading = false
        }
    }

    $: if (range) load()

    onMount(() => {
        loadModules()
        const timer = setInterval(() => { if (document.visibilityState === 'visible') load() }, REFRESH_MS)
        return () => clearInterval(timer)
    })

    const compactFmt = new Intl.NumberFormat('en', { notation: 'compact', maximumFractionDigits: 1 })
    const compact = (n: number) => compactFmt.format(n)
    const sum = (rows: any[], key: string) => rows.reduce((a, r) => a + (Number(r[key]) || 0), 0)
    const ms = (n: number) => (n >= 1000 ? `${(n / 1000).toFixed(2)}s` : `${n.toFixed(2)}ms`)

    const ago = (iso: string | null) => {
        if (!iso) return '-'
        const s = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 1000))
        if (s < 60) return `${s}s`
        if (s < 3600) return `${Math.floor(s / 60)}m`
        if (s < 86400) return `${Math.floor(s / 3600)}h`
        return `${Math.floor(s / 86400)}d`
    }
    const enc = encodeURIComponent
    const exceptionHref = (e: { refId: string | null }) => (e.refId ? `#/exceptions/${enc(e.refId)}` : '#/exceptions')
    const methodCls = (m: string) =>
        m === 'DELETE' ? 'bg-red-950/70 text-red-400'
        : m === 'POST' ? 'bg-blue-950/70 text-blue-400'
        : m === 'PUT' || m === 'PATCH' ? 'bg-amber-950/70 text-amber-400'
        : 'bg-emerald-950/70 text-brand-text'

    $: fmtTs = (iso: string) =>
        new Intl.DateTimeFormat('en-US', {
            month: 'short', day: '2-digit', year: 'numeric',
            hour: '2-digit', minute: '2-digit', second: '2-digit',
            hour12: clock === '12h', timeZone: tz === 'utc' ? 'UTC' : undefined
        }).format(new Date(iso))

    $: m = metrics
    $: reqOk = m ? sum(m.requests, 'ok') : 0
    $: req4 = m ? sum(m.requests, 'clientError') : 0
    $: req5 = m ? sum(m.requests, 'serverError') : 0
    $: excHandled = m ? sum(m.exceptions, 'handled') : 0
    $: excUnhandled = m ? sum(m.exceptions, 'unhandled') : 0
    $: excTotal = excHandled + excUnhandled
    $: jobsProcessed = m ? sum(m.jobs, 'processed') : 0
    $: jobsFailed = m ? sum(m.jobs, 'failed') : 0
    $: jobsReleased = m ? sum(m.jobs, 'released') : 0

    const selectCls = 'kp-input appearance-none pr-8'
</script>

<div class="min-h-full bg-bg-main text-text-main">
    <!-- Toolbar -->
    <div class="sticky top-0 z-10 flex min-h-[53px] flex-wrap items-center justify-between gap-3 border-b border-border-subtle bg-bg-chrome/95 px-5 py-2 backdrop-blur">
        <div class="flex items-center gap-3">
            <BackToSite />
            <span class="h-4 w-px bg-border-subtle" aria-hidden="true"></span>
            <h1 class="text-[15px] font-medium text-text-strong">Dashboard</h1>
        </div>

        <div class="flex flex-wrap items-center gap-2">
            {#if modules.length > 1}
                <div class="relative">
                    <select
                        value={currentModule}
                        on:change={(e) => switchModule(e.currentTarget.value)}
                        class={selectCls}
                        aria-label="Module"
                    >
                        {#each modules as mod}
                            <option value={mod.name} title={mod.basePackage}>{mod.name}</option>
                        {/each}
                    </select>
                    <ChevronDown class="pointer-events-none absolute right-2 top-2.5 h-4 w-4 text-text-muted" />
                </div>
            {/if}
            <div class="flex rounded-sm border border-border-strong bg-bg-surface p-0.5" role="group" aria-label="Time range">
                {#each RANGES as r}
                    <button
                        on:click={() => (range = r)}
                        aria-pressed={range === r}
                        class="h-8 rounded-sm px-3 text-sm font-semibold uppercase transition-colors {range === r ? 'bg-brand-primary text-text-strong' : 'text-text-muted hover:text-text-strong'}"
                    >{r}</button>
                {/each}
            </div>
            <div class="relative">
                <select bind:value={tz} class={selectCls} aria-label="Time zone">
                    <option value="local">Local</option>
                    <option value="utc">UTC</option>
                </select>
                <ChevronDown class="pointer-events-none absolute right-2 top-2.5 h-4 w-4 text-text-muted" />
            </div>
            <div class="relative">
                <select bind:value={clock} class={selectCls} aria-label="Clock format">
                    <option value="12h">12h</option>
                    <option value="24h">24h</option>
                </select>
                <ChevronDown class="pointer-events-none absolute right-2 top-2.5 h-4 w-4 text-text-muted" />
            </div>
        </div>
    </div>

    <div class="mx-auto w-full max-w-[1600px] space-y-10 px-5 py-10 sm:px-8">
        {#if error && !m}
            <div class="rounded-sm border border-red-900/60 bg-red-950/20 p-6 text-red-300">
                <h3 class="text-lg font-semibold text-red-400">Can't reach the KraftPulse agent</h3>
                <p class="mt-1 text-sm text-red-300/80">{error}. Check that the application is running, then reload.</p>
            </div>
        {:else if !m || loading}
            <div class="flex flex-col items-center justify-center space-y-3 py-24">
                <div class="h-8 w-8 animate-spin rounded-full border-2 border-brand-primary/20 border-t-brand-primary"></div>
                <p class="font-mono text-xs text-text-faint">Loading metrics…</p>
            </div>
        {:else}
            {#if error}
                <p class="font-mono text-xs text-amber-400">Refresh failed: {error}. Showing the last loaded data.</p>
            {/if}

            <!-- Activity -->
            <section class="space-y-5">
                <h2 class="flex items-center gap-3 text-xl font-semibold text-text-strong"><LayoutGrid class="h-6 w-6 text-text-muted" />Activity</h2>
                <div class="grid grid-cols-1 gap-5 xl:grid-cols-2">
                    <ChartCard
                        title="Requests"
                        href="#/requests"
                        value={compact(reqOk + req4 + req5)}
                        legend={[
                            { label: '1/2/3XX', color: GRAY, value: compact(reqOk) },
                            { label: '4XX', color: AMBER, value: compact(req4) },
                            { label: '5XX', color: RED, value: compact(req5) }
                        ]}
                        from={fmtTs(m.from)} to={fmtTs(m.to)}
                    >
                        <BarChart data={m.requests} format={fmtTs} height={190} series={[
                            { key: 'ok', label: '1/2/3XX', color: GRAY },
                            { key: 'clientError', label: '4XX', color: AMBER },
                            { key: 'serverError', label: '5XX', color: RED }
                        ]} />
                    </ChartCard>

                    <ChartCard
                        title="Duration"
                        href="#/requests"
                        value={`${ms(m.requestDurationSummary.minMs)} - ${ms(m.requestDurationSummary.maxMs)}`}
                        legend={[
                            { label: 'AVG', color: GRAY, value: ms(m.requestDurationSummary.avgMs) },
                            { label: 'P95', color: ORANGE, value: ms(m.requestDurationSummary.p95Ms) }
                        ]}
                        from={fmtTs(m.from)} to={fmtTs(m.to)}
                    >
                        <AreaChart data={m.requestDuration} format={fmtTs} height={190} series={[
                            { key: 'p95', label: 'P95', color: ORANGE, area: true },
                            { key: 'avg', label: 'AVG', color: GRAY }
                        ]} />
                    </ChartCard>
                </div>
            </section>

            <!-- Application -->
            <section class="space-y-5">
                <h2 class="flex items-center gap-3 text-xl font-semibold text-text-strong"><Monitor class="h-6 w-6 text-text-muted" />Application</h2>
                <div class="grid grid-cols-1 gap-5 xl:grid-cols-2">
                    <section class="rounded-sm border border-border-strong bg-bg-surface p-5">
                        <a href="#/exceptions" class="inline-block rounded-sm bg-red-950/70 px-2 py-1 text-xs font-semibold uppercase tracking-wide text-red-400 hover:bg-red-900/70">Exceptions</a>
                        <h3 class="mt-4 text-[28px] font-bold leading-tight text-text-strong">
                            {excTotal} {excTotal === 1 ? 'exception' : 'exceptions'} reported in the last {range}.
                        </h3>
                        <p class="mt-1 text-text-muted">Errors have impacted {m.affectedUsers} {m.affectedUsers === 1 ? 'user' : 'users'}.</p>

                        <div class="mt-5">
                            <ChartCard
                                nested
                                title="Exceptions"
                                href="#/exceptions"
                                value={String(excTotal)}
                                legend={[
                                    { label: 'Handled', color: GREEN, value: String(excHandled) },
                                    { label: 'Unhandled', color: RED, value: String(excUnhandled) }
                                ]}
                            >
                                <BarChart data={m.exceptions} format={fmtTs} height={150} series={[
                                    { key: 'handled', label: 'Handled', color: GREEN },
                                    { key: 'unhandled', label: 'Unhandled', color: RED }
                                ]} />
                            </ChartCard>
                        </div>
                    </section>

                    <div class="space-y-5">
                        <ChartCard
                            title="Jobs"
                            href="#/scheduled"
                            value={compact(jobsProcessed + jobsFailed + jobsReleased)}
                            legend={[
                                { label: 'Failed', color: RED, value: compact(jobsFailed) },
                                { label: 'Processed', color: GRAY, value: compact(jobsProcessed) },
                                { label: 'Released', color: AMBER, value: compact(jobsReleased) }
                            ]}
                            from={fmtTs(m.from)} to={fmtTs(m.to)}
                        >
                            <BarChart data={m.jobs} format={fmtTs} height={150} series={[
                                { key: 'processed', label: 'Processed', color: GRAY },
                                { key: 'released', label: 'Released', color: AMBER },
                                { key: 'failed', label: 'Failed', color: RED }
                            ]} />
                        </ChartCard>

                        <ChartCard
                            title="Job duration"
                            href="#/scheduled"
                            value={`${ms(m.jobDurationSummary.minMs)} - ${ms(m.jobDurationSummary.maxMs)}`}
                            legend={[
                                { label: 'AVG', color: GRAY, value: ms(m.jobDurationSummary.avgMs) },
                                { label: 'P95', color: ORANGE, value: ms(m.jobDurationSummary.p95Ms) }
                            ]}
                            from={fmtTs(m.from)} to={fmtTs(m.to)}
                        >
                            <AreaChart data={m.jobDuration} format={fmtTs} height={110} series={[
                                { key: 'p95', label: 'P95', color: ORANGE, area: true },
                                { key: 'avg', label: 'AVG', color: GRAY }
                            ]} />
                        </ChartCard>
                    </div>
                </div>
            </section>

            <!-- Performance -->
            <section class="space-y-5">
                <h2 class="flex items-center gap-3 text-xl font-semibold text-text-strong"><Gauge class="h-6 w-6 text-text-muted" />Performance</h2>
                <div class="grid grid-cols-1 gap-5 xl:grid-cols-2">
                    <ListCard title="Slow routes" subtitle="slowest first, last {range}" href="#/requests" linkLabel="View all requests"
                        icon={Globe} empty={!(m.slowRoutes ?? []).length} emptyText="No requests recorded in this period.">
                        <div class="grid grid-cols-[72px_1fr_64px_88px] gap-3 px-3 pb-2 text-xs font-semibold uppercase tracking-wide text-text-faint">
                            <span>Method</span><span>Route</span><span class="text-right">Count</span><span class="text-right">Slowest</span>
                        </div>
                        <div class="space-y-1.5">
                            {#each m.slowRoutes ?? [] as r}
                                <a href={r.id ? `#/requests/${enc(r.id)}` : '#/requests'}
                                    class="grid grid-cols-[72px_1fr_64px_88px] items-center gap-3 rounded-sm bg-bg-inset px-3 py-3 hover:bg-bg-hover">
                                    <span class="w-fit rounded-sm px-1.5 py-0.5 font-mono text-[11px] font-bold {methodCls(r.method)}">{r.method}</span>
                                    <div class="min-w-0">
                                        <p class="truncate font-mono text-sm text-text-main" title={r.route}>{r.route}</p>
                                        {#if r.handler}<p class="truncate text-xs text-text-faint">{r.handler}</p>{/if}
                                    </div>
                                    <span class="text-right font-mono text-sm text-text-main">{r.count}</span>
                                    <span class="text-right font-mono text-sm text-text-strong">{ms(r.slowestMs)}</span>
                                </a>
                            {/each}
                        </div>
                    </ListCard>

                    <ListCard title="Slow queries" subtitle="slowest first, last {range}" href="#/queries" linkLabel="View all queries"
                        icon={Database} empty={!(m.slowQueries ?? []).length} emptyText="No queries recorded in this period.">
                        <div class="grid grid-cols-[1fr_64px_88px] gap-3 px-3 pb-2 text-xs font-semibold uppercase tracking-wide text-text-faint">
                            <span>Query</span><span class="text-right">Count</span><span class="text-right">Slowest</span>
                        </div>
                        <div class="space-y-1.5">
                            {#each m.slowQueries ?? [] as q}
                                <a href={q.id ? `#/queries/${enc(q.id)}` : '#/queries'}
                                    class="grid grid-cols-[1fr_64px_88px] items-center gap-3 rounded-sm bg-bg-inset px-3 py-3 hover:bg-bg-hover">
                                    <div class="min-w-0">
                                        <p class="truncate font-mono text-sm text-text-main" title={q.query}>{q.query}</p>
                                        {#if q.location}<p class="truncate text-xs text-text-faint">{q.location}</p>{/if}
                                    </div>
                                    <span class="text-right font-mono text-sm text-text-main">{q.count}</span>
                                    <span class="text-right font-mono text-sm text-text-strong">{ms(q.slowestMs)}</span>
                                </a>
                            {/each}
                        </div>
                    </ListCard>

                    <div class="xl:col-span-2">
                        <ListCard title="Exceptions" subtitle="most frequent, last {range}" href="#/exceptions" linkLabel="View all exceptions"
                            icon={AlertTriangle} empty={!(m.topExceptions ?? []).length} emptyText="No exceptions captured. Application running cleanly.">
                            <div class="grid grid-cols-[1fr_72px_64px] gap-3 px-3 pb-2 text-xs font-semibold uppercase tracking-wide text-text-faint">
                                <span>Source</span><span class="text-right">Latest</span><span class="text-right">Count</span>
                            </div>
                            <div class="space-y-1.5">
                                {#each m.topExceptions ?? [] as e}
                                    <a href={exceptionHref(e)}
                                        class="grid grid-cols-[1fr_72px_64px] items-center gap-3 rounded-sm bg-bg-inset px-3 py-3 hover:bg-bg-hover">
                                        <div class="min-w-0">
                                            <p class="truncate font-mono text-sm text-text-main" title={e.title}>{e.title}</p>
                                            {#if e.location}<p class="truncate text-xs text-text-faint">{e.location}</p>{/if}
                                        </div>
                                        <span class="text-right font-mono text-sm text-text-main">{ago(e.latest)}</span>
                                        <span class="text-right font-mono text-sm text-text-strong">{e.count}</span>
                                    </a>
                                {/each}
                            </div>
                        </ListCard>
                    </div>
                </div>
            </section>

            <!-- Resources: JVM-wide, so it ignores the module selector -->
            <section class="space-y-5">
                <h2 class="flex items-center gap-3 text-xl font-semibold text-text-strong"><Cpu class="h-6 w-6 text-text-muted" />Resources</h2>
                <ResourceCard {range} {fmtTs} />
            </section>

            <!-- Cache: counters since startup, so it does not follow the time range -->
            <section class="space-y-5">
                <h2 class="flex items-center gap-3 text-xl font-semibold text-text-strong"><Layers class="h-6 w-6 text-text-muted" />Cache</h2>
                <CacheCard />
            </section>
        {/if}
    </div>
</div>