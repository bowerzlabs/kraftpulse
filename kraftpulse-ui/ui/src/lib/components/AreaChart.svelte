<script lang="ts">
    type Series = { key: string; label: string; color: string; area?: boolean }

    export let data: Record<string, any>[] = []
    export let series: Series[]
    export let height = 150
    export let format: (ts: string) => string = (s) => s

    const W = 1000

    function smooth(p: number[][]): string {
        if (!p.length) return ''
        let d = `M${p[0][0]},${p[0][1]}`
        for (let i = 1; i < p.length; i++) {
            const mx = (p[i - 1][0] + p[i][0]) / 2
            d += ` C${mx},${p[i - 1][1]} ${mx},${p[i][1]} ${p[i][0]},${p[i][1]}`
        }
        return d
    }

    function build(rows: Record<string, any>[], defs: Series[], max: number, h: number) {
        const n = rows.length
        return defs.map((s) => {
            const pts = rows.map((r, i) => [n > 1 ? (i * W) / (n - 1) : W / 2, h - ((Number(r[s.key]) || 0) / max) * h])
            const d = smooth(pts)
            const area = s.area && pts.length ? `${d} L${pts[n - 1][0]},${h} L${pts[0][0]},${h} Z` : null
            return { ...s, d, area }
        })
    }

    $: max = Math.max(1, ...data.flatMap((r) => series.map((s) => Number(r[s.key]) || 0))) * 1.1
    $: lines = build(data, series, max, height)
    $: colW = data.length ? W / data.length : W
</script>

<svg viewBox="0 0 {W} {height}" preserveAspectRatio="none" class="block w-full" style="height:{height}px" role="img">
    {#each [0, 1, 2, 3] as g}
        <line x1="0" x2={W} y1={(g * height) / 4} y2={(g * height) / 4} stroke="#232323" vector-effect="non-scaling-stroke" />
    {/each}
    {#each lines as l}
        {#if l.area}<path d={l.area} fill={l.color} fill-opacity="0.16" />{/if}
    {/each}
    {#each lines as l}
        <path d={l.d} fill="none" stroke={l.color} stroke-width="2" stroke-linejoin="round" vector-effect="non-scaling-stroke" />
    {/each}
    {#each data as d, i}
        <rect x={i * colW} y="0" width={colW} {height} fill="transparent">
            <title>{[format(d.ts), ...series.map((s) => `${s.label}: ${(Number(d[s.key]) || 0).toFixed(2)} ms`)].join('\n')}</title>
        </rect>
    {/each}
</svg>