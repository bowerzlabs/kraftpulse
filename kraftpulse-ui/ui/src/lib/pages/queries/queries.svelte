<script lang="ts">
    import { onMount } from 'svelte'
    import { getQueries, type PagedResponse, type QueryEventSummary } from '../../api/kraftpulse'
    import PageShell from '../../components/PageShell.svelte'
    import Pagination from '../../components/Pagination.svelte'
    import SegmentedControl from '../../components/SegmentedControl.svelte'
    import SelectBox from '../../components/SelectBox.svelte'
    import SearchBox from '../../components/SearchBox.svelte'
    import { ago, enc, ms } from '../../api/format'

    const FLAGS = [
        { value: '', label: 'All' },
        { value: 'slow', label: 'Slow' },
        { value: 'nplus1', label: 'N+1' },
        { value: 'error', label: 'Errors' }
    ]
    const OPERATIONS = [{ value: '', label: 'All operations' }, ...['SELECT', 'INSERT', 'UPDATE', 'DELETE'].map((o) => ({ value: o, label: o }))]
    const SIZES = [20, 50, 100].map((n) => ({ value: String(n), label: `${n} per page` }))
    const REFRESH_MS = 10000

    let page = 1
    let size = 20
    let operation = ''
    let flag = ''
    let searchInput = ''
    let search = ''

    let result: PagedResponse<QueryEventSummary> | null = null
    let error: string | null = null
    let loading = true
    let seq = 0
    let debounce: ReturnType<typeof setTimeout> | undefined

    async function load(p: number, s: number, op: string, f: string, q: string) {
        const mine = ++seq
        try {
            const next = await getQueries({ page: p, size: s, operation: op, flag: f, search: q })
            if (mine === seq) { result = next; error = null }
        } catch (e) {
            if (mine === seq) error = e instanceof Error ? e.message : 'Failed to load queries'
        } finally {
            if (mine === seq) loading = false
        }
    }

    $: load(page, size, operation, flag, search)

    onMount(() => {
        const timer = setInterval(() => {
            if (document.visibilityState === 'visible' && page === 1) load(page, size, operation, flag, search)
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
    $: filtered = !!(operation || flag || search)

    const opCls = (op: string) =>
        op === 'DELETE' ? 'bg-red-950/70 text-red-400'
        : op === 'INSERT' ? 'bg-blue-950/70 text-blue-400'
        : op === 'UPDATE' ? 'bg-amber-950/70 text-amber-400'
        : 'bg-emerald-950/70 text-brand-text'
    const location = (q: QueryEventSummary) => (q.repositoryClass ? `${q.repositoryClass}${q.repositoryMethod ? `#${q.repositoryMethod}` : ''}` : null)
    const cols = 'grid grid-cols-[auto_minmax(0,1fr)_auto] lg:grid-cols-[90px_minmax(0,1fr)_170px_100px_100px] items-center gap-3'
</script>

<PageShell title="Queries" meta="{total} {total === 1 ? 'query' : 'queries'}{filtered ? ' match' : ''}">
    <div class="flex flex-wrap items-center gap-2">
        <SearchBox bind:value={searchInput} on:input={onSearchInput} placeholder="Search SQL…" />
        <SegmentedControl options={FLAGS} value={flag} label="Flag" on:change={(e) => { flag = e.detail; page = 1 }} />
        <SelectBox options={OPERATIONS} value={operation} label="Operation" on:change={(e) => { operation = e.detail; page = 1 }} />
        <div class="ml-auto">
            <SelectBox options={SIZES} value={String(size)} label="Rows per page" on:change={(e) => { size = Number(e.detail); page = 1 }} />
        </div>
    </div>

    {#if error && !result}
        <div class="rounded-sm border border-red-900/60 bg-red-950/20 p-6 text-red-300">
            <h3 class="text-lg font-semibold text-red-400">Couldn't load queries</h3>
            <p class="mt-1 text-sm text-red-300/80">{error}</p>
        </div>
    {:else if loading && !result}
        <div class="flex flex-col items-center justify-center space-y-3 py-24">
            <div class="h-8 w-8 animate-spin rounded-full border-2 border-brand-primary/20 border-t-brand-primary"></div>
            <p class="font-mono text-xs text-text-faint">Loading queries…</p>
        </div>
    {:else}
        {#if error}<p class="font-mono text-xs text-amber-400">Refresh failed: {error}. Showing the last loaded data.</p>{/if}

        <section class="rounded-sm border border-border-strong bg-bg-surface">
            <div class="hidden px-3 pb-2 pt-4 text-xs font-semibold uppercase tracking-wide text-text-faint lg:grid {cols}">
                <span class="pl-2">Type</span><span>Query</span><span>Flags</span>
                <span class="text-right">Duration</span><span class="text-right">When</span>
            </div>

            <div class="space-y-1.5 p-3 lg:pt-0">
                {#each rows as q (q.id)}
                    <a href={`#/queries/${enc(q.id)}`} class="{cols} rounded-sm bg-bg-inset px-3 py-3 hover:bg-bg-hover">
                        <span class="w-fit rounded-sm px-1.5 py-0.5 font-mono text-[11px] font-bold {opCls(q.operationType)}">{q.operationType}</span>

                        <div class="min-w-0">
                            <p class="truncate font-mono text-sm text-text-main" title={q.normalizedQuery}>{q.normalizedQuery}</p>
                            {#if location(q)}<p class="truncate text-xs text-text-faint" title={location(q) ?? ''}>{location(q)}</p>{/if}
                        </div>

                        <div class="hidden flex-wrap gap-1 lg:flex">
                            {#if q.isSlow}<span class="rounded-sm bg-amber-950/70 px-1.5 py-0.5 font-mono text-[10px] font-bold text-amber-400">SLOW</span>{/if}
                            {#if q.isNPlusOneSuspect}<span class="rounded-sm bg-amber-950/70 px-1.5 py-0.5 font-mono text-[10px] font-bold text-amber-400">N+1</span>{/if}
                            {#if q.isError}<span class="rounded-sm bg-red-950/70 px-1.5 py-0.5 font-mono text-[10px] font-bold text-red-400">ERROR</span>{/if}
                        </div>

                        <span class="text-right font-mono text-sm {q.isSlow ? 'text-amber-400' : 'text-text-strong'}">{ms(q.durationMs)}</span>
                        <span class="hidden text-right font-mono text-xs text-text-faint lg:block" title={new Date(q.startedAt).toLocaleString()}>{ago(q.startedAt)}</span>
                    </a>
                {:else}
                    <p class="px-3 py-12 text-center font-mono text-xs text-text-faint">
                        {filtered ? 'No queries match these filters.' : 'No queries recorded yet.'}
                    </p>
                {/each}
            </div>

            <Pagination {page} {size} {total} {pages} on:change={(e) => (page = e.detail)} />
        </section>
    {/if}
</PageShell>