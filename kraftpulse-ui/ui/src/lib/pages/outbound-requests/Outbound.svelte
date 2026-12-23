<script lang="ts">
    import { onMount } from 'svelte'
    import { getOutboundCalls, type OutboundSummary, type PagedResponse } from '../../api/kraftpulse'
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
        { value: 'error', label: 'Failed' }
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

    let result: PagedResponse<OutboundSummary> | null = null
    let error: string | null = null
    let loading = true
    let seq = 0
    let debounce: ReturnType<typeof setTimeout> | undefined

    async function load(p: number, s: number, m: string, st: string, q: string) {
        const mine = ++seq
        try {
            const next = await getOutboundCalls({ page: p, size: s, method: m, status: st, search: q })
            if (mine === seq) { result = next; error = null }
        } catch (e) {
            if (mine === seq) error = e instanceof Error ? e.message : 'Failed to load outgoing requests'
        } finally {
            if (mine === seq) loading = false
        }
    }

    $: load(page, size, method, status, search)

    onMount(() => {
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

    const failed = (r: OutboundSummary) => !!(r.error ?? r.isError)
    // -1 means no response arrived; show it as a failure rather than a number
    const code = (r: OutboundSummary) => (r.statusCode < 0 ? null : r.statusCode)
    const cols = 'grid grid-cols-[auto_minmax(0,1fr)_auto] lg:grid-cols-[150px_minmax(0,1fr)_160px_100px_100px] items-center gap-3'
</script>

<PageShell title="Outgoing requests" meta="{total} {total === 1 ? 'call' : 'calls'}{filtered ? ' match' : ''}">
    <div class="flex flex-wrap items-center gap-2">
        <SearchBox bind:value={searchInput} on:input={onSearchInput} placeholder="Search host or URL…" />
        <SegmentedControl options={STATUSES} value={status} label="Status" on:change={(e) => { status = e.detail; page = 1 }} />
        <SelectBox options={METHODS} value={method} label="Method" on:change={(e) => { method = e.detail; page = 1 }} />
        <div class="ml-auto">
            <SelectBox options={SIZES} value={String(size)} label="Rows per page" on:change={(e) => { size = Number(e.detail); page = 1 }} />
        </div>
    </div>

    {#if error && !result}
        <div class="rounded-sm border border-red-900/60 bg-red-950/20 p-6 text-red-300">
            <h3 class="text-lg font-semibold text-red-400">Couldn't load outgoing requests</h3>
            <p class="mt-1 text-sm text-red-300/80">{error}</p>
        </div>
    {:else if loading && !result}
        <div class="flex flex-col items-center justify-center space-y-3 py-24">
            <div class="h-8 w-8 animate-spin rounded-full border-2 border-brand-primary/20 border-t-brand-primary"></div>
            <p class="font-mono text-xs text-text-faint">Loading outgoing requests…</p>
        </div>
    {:else}
        {#if error}<p class="font-mono text-xs text-amber-400">Refresh failed: {error}. Showing the last loaded data.</p>{/if}

        <section class="rounded-sm border border-border-strong bg-bg-surface">
            <div class="hidden px-3 pb-2 pt-4 text-xs font-semibold uppercase tracking-wide text-text-faint lg:grid {cols}">
                <span class="pl-2">Request</span><span>Destination</span><span>Client</span>
                <span class="text-right">Duration</span><span class="text-right">When</span>
            </div>

            <div class="space-y-1.5 p-3 lg:pt-0">
                {#each rows as r (r.id)}
                    <a href={`#/outbound/${enc(r.id)}`} class="{cols} rounded-sm bg-bg-inset px-3 py-3 hover:bg-bg-hover">
                        <div class="flex items-center gap-1.5">
                            <span class="rounded-sm px-1.5 py-0.5 font-mono text-[11px] font-bold {methodCls(r.httpMethod)}">{r.httpMethod}</span>
                            <span class="rounded-sm border px-1.5 py-0.5 font-mono text-[11px] font-bold {failed(r) && code(r) === null ? 'border-red-800/60 bg-red-950/60 text-red-400' : statusCls(code(r))}">{code(r) ?? 'ERR'}</span>
                        </div>

                        <div class="min-w-0">
                            <p class="truncate font-mono text-sm text-text-main" title={r.host}>{r.host}</p>
                            <p class="truncate font-mono text-xs {failed(r) ? 'text-red-400/80' : 'text-text-faint'}" title={r.path}>
                                {failed(r) && r.errorType ? r.errorType : r.path}
                            </p>
                        </div>

                        <div class="hidden min-w-0 lg:block">
                            <p class="truncate text-sm text-text-main">{r.targetService ?? '—'}</p>
                            {#if r.clientType}<p class="truncate text-xs text-text-faint">{r.clientType}</p>{/if}
                        </div>

                        <span class="text-right font-mono text-sm {r.durationMs >= 1000 ? 'text-amber-400' : 'text-text-strong'}">{ms(r.durationMs)}</span>
                        <span class="hidden text-right font-mono text-xs text-text-faint lg:block" title={new Date(r.timestamp).toLocaleString()}>{ago(r.timestamp)}</span>
                    </a>
                {:else}
                    <p class="px-3 py-12 text-center font-mono text-xs text-text-faint">
                        {filtered ? 'No calls match these filters.' : 'No outgoing requests recorded yet.'}
                    </p>
                {/each}
            </div>

            <Pagination {page} {size} {total} {pages} on:change={(e) => (page = e.detail)} />
        </section>
    {/if}
</PageShell>