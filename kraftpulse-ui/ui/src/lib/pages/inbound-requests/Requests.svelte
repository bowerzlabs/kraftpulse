<script lang="ts">
    import { onMount } from 'svelte'
    import { getRequests, type PagedResponse, type RequestSummary } from '../../api/kraftpulse'
    import PageShell from '../../components/PageShell.svelte'
    import Pagination from '../../components/Pagination.svelte'
    import SegmentedControl from '../../components/SegmentedControl.svelte'
    import SelectBox from '../../components/SelectBox.svelte'
    import SearchBox from '../../components/SearchBox.svelte'
    import { ago, enc, methodCls, ms, statusCls } from '../../api/format'

    const STATUSES = [
        { value: '', label: 'All' },
        { value: '2xx', label: '2xx' },
        { value: '3xx', label: '3xx' },
        { value: '4xx', label: '4xx' },
        { value: '5xx', label: '5xx' },
        { value: 'error', label: 'Errors' }
    ]
    const METHODS = [{ value: '', label: 'All methods' }, ...['GET', 'POST', 'PUT', 'PATCH', 'DELETE'].map((m) => ({ value: m, label: m }))]
    const SIZES = [20, 50, 100].map((n) => ({ value: String(n), label: `${n} per page` }))
    const REFRESH_MS = 10000

    let page = 1
    let size = 20
    let method = ''
    let status = ''
    let searchInput = ''
    let search = ''

    let result: PagedResponse<RequestSummary> | null = null
    let error: string | null = null
    let loading = true
    let seq = 0
    let debounce: ReturnType<typeof setTimeout> | undefined

    // Latest request wins, so a slow response for an old filter can't overwrite a newer one
    async function load(p: number, s: number, m: string, st: string, q: string) {
        const mine = ++seq
        try {
            const next = await getRequests({ page: p, size: s, method: m, status: st, search: q })
            if (mine === seq) { result = next; error = null }
        } catch (e) {
            if (mine === seq) error = e instanceof Error ? e.message : 'Failed to load requests'
        } finally {
            if (mine === seq) loading = false
        }
    }

    $: load(page, size, method, status, search)

    onMount(() => {
        // Keep the first page live; later pages stay put while you read them
        const timer = setInterval(() => {
            if (document.visibilityState === 'visible' && page === 1) load(page, size, method, status, search)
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
    $: filtered = !!(method || status || search)

    const cols = 'grid grid-cols-[auto_minmax(0,1fr)_auto] lg:grid-cols-[150px_minmax(0,1fr)_130px_130px_90px_100px] items-center gap-3'
</script>

<PageShell title="Requests" meta="{total} {total === 1 ? 'request' : 'requests'}{filtered ? ' match' : ''}">
    <div class="flex flex-wrap items-center gap-2">
        <SearchBox bind:value={searchInput} on:input={onSearchInput} placeholder="Search path…" />
        <SegmentedControl options={STATUSES} value={status} label="Status" on:change={(e) => { status = e.detail; page = 1 }} />
        <SelectBox options={METHODS} value={method} label="Method" on:change={(e) => { method = e.detail; page = 1 }} />
        <div class="ml-auto">
            <SelectBox options={SIZES} value={String(size)} label="Rows per page" on:change={(e) => { size = Number(e.detail); page = 1 }} />
        </div>
    </div>

    {#if error && !result}
        <div class="rounded-sm border border-danger/40 bg-danger/10 p-6">
            <h3 class="text-lg font-semibold text-danger">Couldn't load requests</h3>
            <p class="mt-1 text-sm text-text-muted">{error}</p>
        </div>
    {:else if loading && !result}
        <div class="flex flex-col items-center justify-center space-y-3 py-24">
            <div class="h-8 w-8 animate-spin rounded-full border-2 border-brand-primary/20 border-t-brand-primary"></div>
            <p class="font-mono text-xs text-text-faint">Loading requests…</p>
        </div>
    {:else}
        {#if error}<p class="font-mono text-xs text-warning">Refresh failed: {error}. Showing the last loaded data.</p>{/if}

        <section class="kp-card">
            <div class="kp-eyebrow hidden px-3 pb-2 pt-4 lg:grid {cols}">
                <span class="pl-2">Request</span><span>Path</span><span>User</span><span>Database</span>
                <span class="text-right">Duration</span><span class="text-right">When</span>
            </div>

            <div class="space-y-1.5 p-3 lg:pt-0">
                {#each rows as r (r.eventId)}
                    <a href={`#/requests/${enc(r.eventId)}`} class="kp-row {cols} px-3 py-3">
                        <div class="flex items-center gap-1.5">
                            <span class="rounded-sm px-1.5 py-0.5 font-mono text-[11px] font-bold {methodCls(r.method)}">{r.method}</span>
                            <span class="rounded-sm border px-1.5 py-0.5 font-mono text-[11px] font-bold {statusCls(r.statusCode)}">{r.statusCode ?? '—'}</span>
                        </div>

                        <div class="min-w-0">
                            <p class="truncate font-mono text-sm text-text-main" title={r.path}>{r.path}</p>
                            {#if r.matchingPattern && r.matchingPattern !== r.path}
                                <p class="truncate font-mono text-xs text-text-faint">{r.matchingPattern}</p>
                            {:else if r.controllerClass}
                                <p class="truncate text-xs text-text-faint">{r.controllerClass}{r.handlerMethod ? `@${r.handlerMethod}` : ''}</p>
                            {/if}
                        </div>

                        <span class="hidden truncate text-sm text-text-muted lg:block">{r.authenticatedUser ?? '—'}</span>

                        <div class="hidden lg:block">
                            <p class="font-mono text-sm text-text-main">{r.queryCount} {r.queryCount === 1 ? 'query' : 'queries'} · {ms(r.queryDurationMs)}</p>
                            {#if r.hasNPlusOne || r.hasException}
                                <p class="mt-1 flex gap-1">
                                    {#if r.hasNPlusOne}<span class="kp-chip kp-chip-warning">N+1</span>{/if}
                                    {#if r.hasException}<span class="kp-chip kp-chip-danger">EXCEPTION</span>{/if}
                                </p>
                            {/if}
                        </div>

                        <span class="text-right font-mono text-sm {r.durationMs >= 1000 ? 'text-warning' : 'text-text-strong'}">{ms(r.durationMs)}</span>
                        <span class="hidden text-right font-mono text-xs text-text-faint lg:block" title={new Date(r.timestamp).toLocaleString()}>{ago(r.timestamp)}</span>
                    </a>
                {:else}
                    <p class="px-3 py-12 text-center font-mono text-xs text-text-faint">
                        {filtered ? 'No requests match these filters.' : 'No requests recorded yet. Make some HTTP calls to see traces populate.'}
                    </p>
                {/each}
            </div>

            <Pagination {page} {size} {total} {pages} on:change={(e) => (page = e.detail)} />
        </section>
    {/if}
</PageShell>