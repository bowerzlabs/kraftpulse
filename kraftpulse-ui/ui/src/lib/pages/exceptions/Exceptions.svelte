<script lang="ts">
    import { onMount } from 'svelte'
    import { getExceptions, type ExceptionSummary, type PagedResponse } from '../../api/kraftpulse'
    import PageShell from '../../components/PageShell.svelte'
    import Pagination from '../../components/Pagination.svelte'
    import SegmentedControl from '../../components/SegmentedControl.svelte'
    import SelectBox from '../../components/SelectBox.svelte'
    import SearchBox from '../../components/SearchBox.svelte'
    import { ago, enc } from '../../api/format'

    const KINDS = [
        { value: '', label: 'All' },
        { value: 'request', label: 'Requests' },
        { value: 'job', label: 'Jobs' }
    ]
    const SORTS = [
        { value: 'recent', label: 'Most recent' },
        { value: 'count', label: 'Most frequent' }
    ]
    const SIZES = [20, 50, 100].map((n) => ({ value: String(n), label: `${n} per page` }))
    const REFRESH_MS = 10000

    let page = 1
    let size = 20
    let kind = ''
    let sort = 'recent'
    let searchInput = ''
    let search = ''

    let result: PagedResponse<ExceptionSummary> | null = null
    let error: string | null = null
    let loading = true
    let seq = 0
    let debounce: ReturnType<typeof setTimeout> | undefined

    async function load(p: number, s: number, k: string, so: string, q: string) {
        const mine = ++seq
        try {
            const next = await getExceptions({ page: p, size: s, kind: k, sort: so, search: q })
            if (mine === seq) { result = next; error = null }
        } catch (e) {
            if (mine === seq) error = e instanceof Error ? e.message : 'Failed to load exceptions'
        } finally {
            if (mine === seq) loading = false
        }
    }

    $: load(page, size, kind, sort, search)

    onMount(() => {
        const timer = setInterval(() => {
            if (document.visibilityState === 'visible' && page === 1) load(page, size, kind, sort, search)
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
    $: filtered = !!(kind || search)

    const source = (e: ExceptionSummary) => (e.requestUri ? `${e.httpMethod ?? ''} ${e.requestUri}`.trim() : 'Background job')
    const origin = (e: ExceptionSummary) => `${e.originClass}#${e.originMethod}${e.lineNumber >= 0 ? `:${e.lineNumber}` : ''}`
    const cols = 'grid grid-cols-[minmax(0,1fr)_auto_auto] lg:grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)_80px_100px] items-center gap-3'
</script>

<PageShell title="Exceptions" meta="{total} {total === 1 ? 'exception' : 'exceptions'}{filtered ? ' match' : ''}">
    <div class="flex flex-wrap items-center gap-2">
        <SearchBox bind:value={searchInput} on:input={onSearchInput} placeholder="Search type, message or class…" />
        <SegmentedControl options={KINDS} value={kind} label="Source" on:change={(e) => { kind = e.detail; page = 1 }} />
        <SelectBox options={SORTS} value={sort} label="Sort by" on:change={(e) => { sort = e.detail; page = 1 }} />
        <div class="ml-auto">
            <SelectBox options={SIZES} value={String(size)} label="Rows per page" on:change={(e) => { size = Number(e.detail); page = 1 }} />
        </div>
    </div>

    {#if error && !result}
        <div class="rounded-sm border border-red-900/60 bg-red-950/20 p-6 text-red-300">
            <h3 class="text-lg font-semibold text-red-400">Couldn't load exceptions</h3>
            <p class="mt-1 text-sm text-red-300/80">{error}</p>
        </div>
    {:else if loading && !result}
        <div class="flex flex-col items-center justify-center space-y-3 py-24">
            <div class="h-8 w-8 animate-spin rounded-full border-2 border-brand-primary/20 border-t-brand-primary"></div>
            <p class="font-mono text-xs text-text-faint">Loading exceptions…</p>
        </div>
    {:else}
        {#if error}<p class="font-mono text-xs text-amber-400">Refresh failed: {error}. Showing the last loaded data.</p>{/if}

        <section class="rounded-sm border border-border-strong bg-bg-surface">
            <div class="hidden px-3 pb-2 pt-4 text-xs font-semibold uppercase tracking-wide text-text-faint lg:grid {cols}">
                <span class="pl-2">Exception</span><span>Source</span>
                <span class="text-right">Count</span><span class="text-right">Last seen</span>
            </div>

            <div class="space-y-1.5 p-3 lg:pt-0">
                {#each rows as e (e.id)}
                    <a href={`#/exceptions/${enc(e.id)}`} class="{cols} rounded-sm bg-bg-inset px-3 py-3 hover:bg-bg-hover">
                        <div class="min-w-0">
                            <p class="truncate font-mono text-sm font-semibold text-red-400" title={e.exceptionType}>{e.simpleName}</p>
                            <p class="truncate text-xs text-text-muted" title={e.message}>{e.message || 'No message'}</p>
                        </div>

                        <div class="hidden min-w-0 lg:block">
                            <p class="truncate font-mono text-sm text-text-main" title={source(e)}>{source(e)}</p>
                            <p class="truncate font-mono text-xs text-text-faint" title={origin(e)}>{origin(e)}</p>
                        </div>

                        <span class="text-right font-mono text-sm text-text-strong">{e.occurrenceCount}</span>
                        <span class="text-right font-mono text-xs text-text-faint" title={new Date(e.lastSeen).toLocaleString()}>{ago(e.lastSeen)}</span>
                    </a>
                {:else}
                    <p class="px-3 py-12 text-center font-mono text-xs text-text-faint">
                        {filtered ? 'No exceptions match these filters.' : 'No exceptions captured. Application running cleanly.'}
                    </p>
                {/each}
            </div>

            <Pagination {page} {size} {total} {pages} on:change={(e) => (page = e.detail)} />
        </section>
    {/if}
</PageShell>