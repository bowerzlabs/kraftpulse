<script lang="ts">
    import { onMount } from 'svelte'
    import { getScheduledJobs, type PagedResponse, type ScheduledJobSummary } from '../../api/kraftpulse'
    import PageShell from '../../components/PageShell.svelte'
    import Pagination from '../../components/Pagination.svelte'
    import SegmentedControl from '../../components/SegmentedControl.svelte'
    import SelectBox from '../../components/SelectBox.svelte'
    import SearchBox from '../../components/SearchBox.svelte'
    import { ago, enc, ms } from '../../api/format'

    const STATUSES = [
        { value: '', label: 'All' },
        { value: 'success', label: 'Success' },
        { value: 'failed', label: 'Failed' }
    ]
    const TYPES = [
        { value: '', label: 'All types' },
        { value: 'CRON', label: 'Cron' },
        { value: 'FIXED_RATE', label: 'Fixed rate' },
        { value: 'FIXED_DELAY', label: 'Fixed delay' },
        { value: 'ASYNC', label: 'Async' },
        { value: 'APPLICATION_RUNNER', label: 'Application runner' },
        { value: 'COMMAND_LINE_RUNNER', label: 'Command-line runner' },
        { value: 'BACKGROUND', label: 'Background' }
    ]
    const SIZES = [20, 50, 100].map((n) => ({ value: String(n), label: `${n} per page` }))
    const REFRESH_MS = 10000

    let page = 1
    let size = 20
    let status = ''
    let type = ''
    let searchInput = ''
    let search = ''

    let result: PagedResponse<ScheduledJobSummary> | null = null
    let error: string | null = null
    let loading = true
    let seq = 0
    let debounce: ReturnType<typeof setTimeout> | undefined

    // Latest request wins, so a slow response for an old filter can't overwrite a newer one
    async function load(p: number, s: number, st: string, t: string, q: string) {
        const mine = ++seq
        try {
            const next = await getScheduledJobs({ page: p, size: s, status: st, type: t, search: q })
            if (mine === seq) { result = next; error = null }
        } catch (e) {
            if (mine === seq) error = e instanceof Error ? e.message : 'Failed to load jobs'
        } finally {
            if (mine === seq) loading = false
        }
    }

    $: load(page, size, status, type, search)

    onMount(() => {
        const timer = setInterval(() => {
            if (document.visibilityState === 'visible' && page === 1) load(page, size, status, type, search)
        }, REFRESH_MS)
        return () => { clearInterval(timer); clearTimeout(debounce) }
    })

    function onSearchInput() {
        clearTimeout(debounce)
        debounce = setTimeout(() => { search = searchInput.trim(); page = 1 }, 300)
    }

    $: rows = result?.content ?? []
    $: total = result?.totalElements ?? result?.total ?? result?.totalItems ?? rows.length
    $: pages = result?.totalPages ?? Math.max(1, Math.ceil(total / size))
    $: filtered = !!(status || type || search)

    const typeLabel = (t: string) => t.replace(/_/g, ' ')
    const cols = 'grid grid-cols-[auto_minmax(0,1fr)_auto] lg:grid-cols-[110px_minmax(0,1fr)_200px_100px_100px] items-center gap-3'
</script>

<PageShell title="Jobs" meta="{total} {total === 1 ? 'run' : 'runs'}{filtered ? ' match' : ''}">
    <div class="flex flex-wrap items-center gap-2">
        <SearchBox bind:value={searchInput} on:input={onSearchInput} placeholder="Search job name…" />
        <SegmentedControl options={STATUSES} value={status} label="Status" on:change={(e) => { status = e.detail; page = 1 }} />
        <SelectBox options={TYPES} value={type} label="Type" on:change={(e) => { type = e.detail; page = 1 }} />
        <div class="ml-auto">
            <SelectBox options={SIZES} value={String(size)} label="Rows per page" on:change={(e) => { size = Number(e.detail); page = 1 }} />
        </div>
    </div>

    {#if error && !result}
        <div class="rounded-sm border border-red-900/60 bg-red-950/20 p-6 text-red-300">
            <h3 class="text-lg font-semibold text-red-400">Couldn't load jobs</h3>
            <p class="mt-1 text-sm text-red-300/80">{error}</p>
        </div>
    {:else if loading && !result}
        <div class="flex flex-col items-center justify-center space-y-3 py-24">
            <div class="h-8 w-8 animate-spin rounded-full border-2 border-brand-primary/20 border-t-brand-primary"></div>
            <p class="font-mono text-xs text-text-faint">Loading jobs…</p>
        </div>
    {:else}
        {#if error}<p class="font-mono text-xs text-amber-400">Refresh failed: {error}. Showing the last loaded data.</p>{/if}

        <section class="rounded-sm border border-border-strong bg-bg-surface">
            <div class="hidden px-3 pb-2 pt-4 text-xs font-semibold uppercase tracking-wide text-text-faint lg:grid {cols}">
                <span class="pl-2">Status</span><span>Job</span><span>Trigger</span>
                <span class="text-right">Duration</span><span class="text-right">When</span>
            </div>

            <div class="space-y-1.5 p-3 lg:pt-0">
                {#each rows as r (r.id)}
                    <a href={`#/scheduled/${enc(r.id)}`} class="{cols} rounded-sm bg-bg-inset px-3 py-3 hover:bg-bg-hover">
                        <span class="w-fit rounded-sm px-1.5 py-0.5 font-mono text-[11px] font-bold {r.error ? 'bg-red-950/70 text-red-400' : 'bg-emerald-950/70 text-brand-text'}">
                            {r.error ? 'FAILED' : 'SUCCESS'}
                        </span>

                        <div class="min-w-0">
                            <p class="truncate font-mono text-sm text-text-main" title={r.jobName}>{r.jobName}</p>
                            <p class="truncate text-xs text-text-faint">{r.jobGroup}</p>
                        </div>

                        <div class="hidden min-w-0 lg:block">
                            <p class="text-sm text-text-main">{typeLabel(r.executionType)}</p>
                            {#if r.cronExpression}<p class="truncate font-mono text-xs text-text-faint" title={r.cronExpression}>{r.cronExpression}</p>{/if}
                        </div>

                        <span class="text-right font-mono text-sm text-text-strong">{ms(r.durationMs)}</span>
                        <span class="hidden text-right font-mono text-xs text-text-faint lg:block" title={new Date(r.timestamp).toLocaleString()}>{ago(r.timestamp)}</span>
                    </a>
                {:else}
                    <p class="px-3 py-12 text-center font-mono text-xs text-text-faint">
                        {filtered ? 'No job runs match these filters.' : 'No jobs recorded yet. Scheduled, async and runner jobs appear here once they run.'}
                    </p>
                {/each}
            </div>

            <Pagination {page} {size} {total} {pages} on:change={(e) => (page = e.detail)} />
        </section>
    {/if}
</PageShell>