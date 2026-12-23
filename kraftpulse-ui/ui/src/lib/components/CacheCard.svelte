<script lang="ts">
    import { onMount } from 'svelte'
    import { getCacheStats, getCacheEvents, type CacheStats, type CacheEvent } from '../api/kraftpulse-cache'
    import { chart } from '../api/theme'

    const REFRESH_MS = 15000
    const { neutral: GRAY, amber: AMBER, red: RED, green: GREEN } = chart

    let stats: CacheStats[] | null = null
    let events: CacheEvent[] = []
    let error: string | null = null

    async function load() {
        try {
            const [s, e] = await Promise.all([getCacheStats(), getCacheEvents(10)])
            stats = s
            events = e
            error = null
        } catch (err) {
            error = err instanceof Error ? err.message : 'Failed to load cache metrics'
        }
    }

    onMount(() => {
        load()
        const timer = setInterval(() => { if (document.visibilityState === 'visible') load() }, REFRESH_MS)
        return () => clearInterval(timer)
    })

    const compactFmt = new Intl.NumberFormat('en', { notation: 'compact', maximumFractionDigits: 1 })
    const compact = (n: number) => compactFmt.format(n)
    const pct = (r: number | null) => (r == null ? '–' : `${(r * 100).toFixed(0)}%`)
    const micros = (n: number) => (n >= 1000 ? `${(n / 1000).toFixed(1)}ms` : `${n.toFixed(1)}µs`)

    // Green from 80%, amber from 50%, red below; grey when there were no lookups to judge
    const ratioColor = (r: number | null) => (r == null ? GRAY : r >= 0.8 ? GREEN : r >= 0.5 ? AMBER : RED)
    const ratioOf = (c: CacheStats) => (c.hits + c.misses > 0 ? c.hitRatio : null)

    const ago = (iso: string) => {
        const s = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 1000))
        if (s < 60) return `${s}s`
        if (s < 3600) return `${Math.floor(s / 60)}m`
        return `${Math.floor(s / 3600)}h`
    }

    const isLookup = (e: CacheEvent) => e.action === 'GET' || e.action === 'BULK_GET'
    const result = (e: CacheEvent) =>
        e.errorType ? 'ERROR'
        : e.action === 'GET' ? (e.hitCount > 0 ? 'HIT' : 'MISS')
        : e.action === 'BULK_GET' ? `${e.hitCount}/${e.hitCount + e.missCount}`
        : '–'
    const resultCls = (e: CacheEvent) =>
        e.errorType ? 'bg-red-950/70 text-red-400'
        : !isLookup(e) ? 'bg-bg-hover text-text-muted'
        : e.hitCount > 0 && e.missCount === 0 ? 'bg-emerald-950/70 text-brand-text'
        : e.hitCount === 0 ? 'bg-amber-950/70 text-amber-400'
        : 'bg-blue-950/70 text-blue-400'
    const duration = (e: CacheEvent) => (e.durationMs < 1 ? '<1ms' : `${e.durationMs}ms`)

    $: rows = stats ?? []
    $: totalCalls = rows.reduce((a, r) => a + r.calls, 0)
    $: totalHits = rows.reduce((a, r) => a + r.hits, 0)
    $: totalMisses = rows.reduce((a, r) => a + r.misses, 0)
    $: totalErrors = rows.reduce((a, r) => a + r.errors, 0)
    $: overall = totalHits + totalMisses > 0 ? totalHits / (totalHits + totalMisses) : null
</script>

<section class="rounded-sm border border-border-strong bg-bg-surface p-5">
    <div class="flex flex-wrap items-baseline justify-between gap-2">
        <h3 class="text-base font-semibold text-text-strong">Caches</h3>
        <p class="text-xs text-text-faint">since the application started, all modules</p>
    </div>

    {#if error && !stats}
        <p class="mt-4 font-mono text-xs text-amber-400">{error}</p>
    {:else if !stats}
        <p class="mt-4 font-mono text-xs text-text-faint">Loading…</p>
    {:else if rows.length === 0}
        <p class="py-8 text-center font-mono text-xs text-text-faint">
            No cache activity yet. It appears once the application uses Spring's cache
            (<span class="text-text-muted">@Cacheable</span>, Redis, Caffeine, …), unless
            <span class="text-text-muted">kraftpulse.cache.enabled</span> is false.
        </p>
    {:else}
        {#if error}
            <p class="mt-3 font-mono text-xs text-amber-400">Refresh failed: {error}. Showing the last loaded data.</p>
        {/if}

        <!-- Overall -->
        <div class="mt-4 grid grid-cols-2 gap-3 lg:grid-cols-5">
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">Hit ratio</p>
                <p class="mt-1 font-mono text-lg" style="color:{ratioColor(overall)}">{pct(overall)}</p>
                <p class="text-xs text-text-faint">hits of all lookups</p>
            </div>
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">Hits</p>
                <p class="mt-1 font-mono text-lg text-text-strong">{compact(totalHits)}</p>
                <p class="text-xs text-text-faint">served from cache</p>
            </div>
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">Misses</p>
                <p class="mt-1 font-mono text-lg text-text-strong">{compact(totalMisses)}</p>
                <p class="text-xs text-text-faint">had to be loaded</p>
            </div>
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">Operations</p>
                <p class="mt-1 font-mono text-lg text-text-strong">{compact(totalCalls)}</p>
                <p class="text-xs text-text-faint">gets, puts and evictions</p>
            </div>
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">Errors</p>
                <p class="mt-1 font-mono text-lg {totalErrors > 0 ? 'text-red-400' : 'text-text-strong'}">{compact(totalErrors)}</p>
                <p class="text-xs text-text-faint">cache calls that failed</p>
            </div>
        </div>

        <!-- Per cache -->
        <div class="mt-5 overflow-x-auto">
            <div class="min-w-[760px]">
                <div class="grid grid-cols-[minmax(160px,1fr)_64px_128px_64px_64px_56px_64px_56px_72px] gap-3 px-3 pb-2 text-xs font-semibold uppercase tracking-wide text-text-faint">
                    <span>Cache</span><span class="text-right">Calls</span><span>Hit ratio</span>
                    <span class="text-right">Hits</span><span class="text-right">Misses</span><span class="text-right">Puts</span>
                    <span class="text-right">Evicts</span><span class="text-right">Errors</span><span class="text-right">Avg</span>
                </div>
                <div class="space-y-1.5">
                    {#each rows as c (c.cacheSystem + '/' + c.cacheName)}
                        {@const ratio = ratioOf(c)}
                        <div class="grid grid-cols-[minmax(160px,1fr)_64px_128px_64px_64px_56px_64px_56px_72px] items-center gap-3 rounded-sm bg-bg-inset px-3 py-3">
                            <div class="flex min-w-0 items-center gap-2">
                                <span class="shrink-0 rounded-sm bg-bg-hover px-1.5 py-0.5 font-mono text-[10px] font-bold text-text-muted">{c.cacheSystem}</span>
                                <span class="truncate font-mono text-sm text-text-main" title={c.cacheName}>{c.cacheName}</span>
                            </div>
                            <span class="text-right font-mono text-sm text-text-main">{compact(c.calls)}</span>
                            <div class="flex items-center gap-2">
                                <div class="h-1.5 flex-1 rounded-sm bg-bg-hover">
                                    <div class="h-1.5 rounded-sm" style="width:{ratio == null ? 0 : ratio * 100}%; background:{ratioColor(ratio)}"></div>
                                </div>
                                <span class="w-9 text-right font-mono text-sm text-text-strong">{pct(ratio)}</span>
                            </div>
                            <span class="text-right font-mono text-sm text-text-main">{compact(c.hits)}</span>
                            <span class="text-right font-mono text-sm text-text-main">{compact(c.misses)}</span>
                            <span class="text-right font-mono text-sm text-text-main">{compact(c.puts)}</span>
                            <span class="text-right font-mono text-sm text-text-main">{compact(c.evictions)}</span>
                            <span class="text-right font-mono text-sm {c.errors > 0 ? 'text-red-400' : 'text-text-main'}">{compact(c.errors)}</span>
                            <span class="text-right font-mono text-sm text-text-muted">{micros(c.avgMicros)}</span>
                        </div>
                    {/each}
                </div>
            </div>
        </div>

        <!-- Recent operations -->
        <h4 class="mt-6 text-sm font-semibold text-text-strong">Recent operations</h4>
        <div class="mt-2 overflow-x-auto">
            <div class="min-w-[640px] space-y-1.5">
                {#each events as e (e.id)}
                    <div class="grid grid-cols-[40px_minmax(120px,1fr)_104px_minmax(100px,1.2fr)_64px_56px] items-center gap-3 rounded-sm bg-bg-inset px-3 py-2"
                         title={e.errorMessage ?? undefined}>
                        <span class="font-mono text-xs text-text-faint">{ago(e.timestamp)}</span>
                        <span class="truncate font-mono text-sm text-text-main">{e.cacheName}</span>
                        <span class="font-mono text-xs text-text-muted">{e.action}</span>
                        <span class="truncate font-mono text-sm text-text-muted" title={e.key}>{e.key}</span>
                        <span class="w-fit rounded-sm px-1.5 py-0.5 text-center font-mono text-[11px] font-bold {resultCls(e)}">{result(e)}</span>
                        <span class="text-right font-mono text-xs text-text-faint">{duration(e)}</span>
                    </div>
                {/each}
            </div>
        </div>
    {/if}
</section>