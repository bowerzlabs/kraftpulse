<script lang="ts">
    type Series = { key: string; label: string; color: string }

    export let data: Record<string, any>[] = []
    export let series: Series[] // bottom segment first
    export let height = 150
    export let format: (ts: string) => string = (s) => s

    const W = 1000

    $: max = Math.max(1, ...data.map((d) => series.reduce((a, s) => a + (Number(d[s.key]) || 0), 0))) * 1.08
    $: slot = data.length ? W / data.length : W
    $: barW = Math.max(1, slot * 0.55)
    $: bars = data.map((d, i) => {
        let y = height
        const segs = series
            .map((s) => {
                const v = Number(d[s.key]) || 0
                const h = v > 0 ? Math.max(1, (v / max) * height) : 0
                y -= h
                return { y, h, color: s.color }
            })
            .filter((s) => s.h > 0)
        const tip = [format(d.ts), ...series.map((s) => `${s.label}: ${d[s.key] ?? 0}`)].join('\n')
        return { slotX: i * slot, x: i * slot + (slot - barW) / 2, segs, tip }
    })
</script>

<svg viewBox="0 0 {W} {height}" preserveAspectRatio="none" class="block w-full" style="height:{height}px" role="img">
    {#each [0, 1, 2, 3] as g}
        <line x1="0" x2={W} y1={(g * height) / 4} y2={(g * height) / 4} stroke="#232323" vector-effect="non-scaling-stroke" />
    {/each}
    <line x1="0" x2={W} y1={height} y2={height} stroke="#2a2a2a" vector-effect="non-scaling-stroke" />
    {#each bars as b}
        <g>
            <title>{b.tip}</title>
            <rect x={b.slotX} y="0" width={slot} height={height} fill="transparent" />
            {#each b.segs as s}
                <rect x={b.x} y={s.y} width={barW} height={s.h} fill={s.color} />
            {/each}
        </g>
    {/each}
</svg>