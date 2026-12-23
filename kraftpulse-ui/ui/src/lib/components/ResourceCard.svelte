<script lang="ts">
    import { onMount } from 'svelte'
    import { Cpu } from 'lucide-svelte'
    import { getJvmMetrics, type JvmMetrics } from '../api/kraftpulse-jvm'
    import type { RangeKey } from '../api/kraftpulse'
    import { chart } from '../api/theme'

    export let range: RangeKey
    export let fmtTs: (iso: string) => string

    const REFRESH_MS = 15000
    const { neutral: GRAY, orange: ORANGE, red: RED, green: GREEN } = chart
    const W = 600
    const H = 140

    let data: JvmMetrics | null = null
    let error: string | null = null
    let seq = 0
    let hover: number | null = null

    // Latest request wins, so a slow response for an old range can't overwrite a newer one
    async function load() {
        const mine = ++seq
        try {
            const next = await getJvmMetrics(range)
            if (mine === seq) { data = next; error = null }
        } catch (e) {
            if (mine === seq) error = e instanceof Error ? e.message : 'Failed to load resource metrics'
        }
    }

    $: if (range) load()

    onMount(() => {
        const timer = setInterval(() => { if (document.visibilityState === 'visible') load() }, REFRESH_MS)
        return () => clearInterval(timer)
    })

    function bytes(n: number | null | undefined): string {
        if (n == null || n < 0) return '–'
        const units = ['B', 'KB', 'MB', 'GB', 'TB']
        let v = n
        let i = 0
        while (v >= 1024 && i < units.length - 1) { v /= 1024; i++ }
        return `${v.toFixed(i >= 2 ? 1 : 0)} ${units[i]}`
    }
    const pct = (f: number | null | undefined) => (f == null ? '–' : `${(f * 100).toFixed(0)}%`)
    const ms = (n: number) => (n >= 1000 ? `${(n / 1000).toFixed(2)}s` : `${n}ms`)

    $: buckets = data?.buckets ?? []
    $: latest = data?.latest ?? null
    $: n = buckets.length

    // The chart scales to committed heap, so a huge -Xmx doesn't flatten the line.
    $: yMax = Math.max(1, ...buckets.map((b) => Math.max(b.heapUsedMax, b.heapCommittedMax))) * 1.1
    $: step = n > 1 ? W / (n - 1) : 0
    $: yOf = (v: number) => H - (v / yMax) * H
    $: usedPts = buckets.map((b, i) => `${(i * step).toFixed(1)},${yOf(b.heapUsedMax).toFixed(1)}`)
    $: committedPts = buckets.map((b, i) => `${(i * step).toFixed(1)},${yOf(b.heapCommittedMax).toFixed(1)}`)
    $: usedArea = n > 1 ? `0,${H} ${usedPts.join(' ')} ${((n - 1) * step).toFixed(1)},${H}` : ''

    $: heapPct = latest && latest.heapMaxBytes > 0 ? (latest.heapUsedBytes / latest.heapMaxBytes) * 100 : 0
    $: peakHeap = buckets.reduce((a, b) => Math.max(a, b.heapUsedMax), 0)
    $: gcMs = buckets.reduce((a, b) => a + b.gcTimeMsDelta, 0)
    $: gcCount = buckets.reduce((a, b) => a + b.gcCountDelta, 0)

    function onMove(e: MouseEvent & { currentTarget: SVGSVGElement }) {
        if (n < 2) return
        const r = e.currentTarget.getBoundingClientRect()
        const i = Math.round(((e.clientX - r.left) / r.width) * (n - 1))
        hover = Math.max(0, Math.min(n - 1, i))
    }

    $: hovered = hover != null ? buckets[hover] : null
</script>

<section class="rounded-sm border border-border-strong bg-bg-surface p-5">
    <div class="flex flex-wrap items-baseline justify-between gap-2">
        <h3 class="flex items-center gap-2 text-base font-semibold text-text-strong">
            <Cpu class="h-5 w-5 text-text-muted" />JVM
        </h3>
        <p class="text-xs text-text-faint">whole application, all modules, last {range}</p>
    </div>

    {#if error && !data}
        <p class="mt-4 font-mono text-xs text-amber-400">{error}</p>
    {:else if !data}
        <p class="mt-4 font-mono text-xs text-text-faint">Loading…</p>
    {:else}
        <!-- Live tiles -->
        <div class="mt-4 grid grid-cols-2 gap-3 lg:grid-cols-5">
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">Heap</p>
                <p class="mt-1 font-mono text-lg text-text-strong">{bytes(latest?.heapUsedBytes)}</p>
                <p class="text-xs text-text-faint">of {bytes(latest?.heapMaxBytes)} max · peak {bytes(peakHeap)}</p>
                <div class="mt-2 h-1.5 w-full rounded-sm bg-bg-hover">
                    <div class="h-1.5 rounded-sm" style="width:{Math.min(100, heapPct)}%; background:{heapPct > 85 ? RED : GREEN}"></div>
                </div>
            </div>
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">Memory (RSS)</p>
                <p class="mt-1 font-mono text-lg text-text-strong">{bytes(latest?.rssBytes)}</p>
                <p class="text-xs text-text-faint">{latest?.rssBytes == null ? 'not reported on this OS' : `non-heap ${bytes(latest?.nonHeapUsedBytes)}`}</p>
            </div>
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">CPU</p>
                <p class="mt-1 font-mono text-lg text-text-strong">{pct(latest?.processCpu)}</p>
                <p class="text-xs text-text-faint">machine {pct(latest?.systemCpu)}</p>
            </div>
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">Threads</p>
                <p class="mt-1 font-mono text-lg text-text-strong">{latest?.threadsLive ?? '–'}</p>
                <p class="text-xs text-text-faint">peak {latest?.threadsPeak ?? '–'}</p>
            </div>
            <div class="rounded-sm bg-bg-inset p-3">
                <p class="text-xs font-semibold uppercase tracking-wide text-text-faint">GC pauses</p>
                <p class="mt-1 font-mono text-lg text-text-strong">{gcCount}</p>
                <p class="text-xs text-text-faint">{ms(gcMs)} total in {range}</p>
            </div>
        </div>

        <!-- Heap over time -->
        <div class="mt-5">
            {#if n < 2}
                <p class="py-8 text-center font-mono text-xs text-text-faint">
                    Collecting samples. The first points appear after about a minute.
                </p>
            {:else}
                <p class="mb-2 h-4 font-mono text-xs text-text-muted">
                    {#if hovered}
                        {fmtTs(hovered.ts)} · used {bytes(hovered.heapUsedMax)} · committed {bytes(hovered.heapCommittedMax)}
                        · RSS {bytes(hovered.rssMax)} · CPU {pct(hovered.processCpuAvg)} · GC {ms(hovered.gcTimeMsDelta)}
                    {/if}
                </p>
                <!-- svelte-ignore a11y-no-static-element-interactions -->
                <svg
                    viewBox="0 0 {W} {H}"
                    preserveAspectRatio="none"
                    class="h-36 w-full"
                    role="img"
                    aria-label="Heap used and committed over time"
                    on:mousemove={onMove}
                    on:mouseleave={() => (hover = null)}
                >
                    <polygon points={usedArea} fill={ORANGE} fill-opacity="0.18" />
                    <polyline points={committedPts.join(' ')} fill="none" stroke={GRAY} stroke-width="1.5" vector-effect="non-scaling-stroke" />
                    <polyline points={usedPts.join(' ')} fill="none" stroke={ORANGE} stroke-width="2" vector-effect="non-scaling-stroke" />
                    {#if hover != null}
                        <line x1={hover * step} x2={hover * step} y1="0" y2={H} stroke={GRAY} stroke-width="1" vector-effect="non-scaling-stroke" />
                    {/if}
                </svg>
                <div class="mt-1 flex items-center justify-between font-mono text-[11px] text-text-faint">
                    <span>{fmtTs(buckets[0].ts)}</span>
                    <span class="flex items-center gap-3">
                        <span class="flex items-center gap-1"><span class="inline-block h-2 w-2 rounded-full" style="background:{ORANGE}"></span>Used</span>
                        <span class="flex items-center gap-1"><span class="inline-block h-2 w-2 rounded-full" style="background:{GRAY}"></span>Committed</span>
                    </span>
                    <span>{fmtTs(buckets[n - 1].ts)}</span>
                </div>
            {/if}
        </div>
    {/if}
</section>