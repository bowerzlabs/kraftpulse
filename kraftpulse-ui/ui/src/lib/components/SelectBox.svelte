<script lang="ts">
    import { createEventDispatcher } from 'svelte'
    import { ChevronDown } from 'lucide-svelte'
    import { selectCls } from '../api/format'

    export let options: { value: string; label: string }[]
    export let value = ''
    export let label = ''

    const dispatch = createEventDispatcher<{ change: string }>()
</script>

<div class="relative">
    <select {value} on:change={(e) => dispatch('change', e.currentTarget.value)} class={selectCls} aria-label={label}>
        {#each options as o}<option value={o.value}>{o.label}</option>{/each}
    </select>
    <ChevronDown class="pointer-events-none absolute right-2 top-2.5 h-4 w-4 text-text-muted" />
</div>