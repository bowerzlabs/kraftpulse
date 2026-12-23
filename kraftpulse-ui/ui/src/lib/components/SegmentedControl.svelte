<script lang="ts">
    import { createEventDispatcher } from 'svelte'

    export let options: { value: string; label: string }[]
    export let value = ''
    export let label = ''

    const dispatch = createEventDispatcher<{ change: string }>()
</script>

<div class="flex rounded-sm border border-border-strong bg-bg-surface p-0.5" role="group" aria-label={label}>
    {#each options as o}
        <button
            on:click={() => dispatch('change', o.value)}
            aria-pressed={value === o.value}
            class="h-8 rounded-sm px-3 text-sm font-semibold transition-colors {value === o.value ? 'bg-brand-primary text-text-strong' : 'text-text-muted hover:text-text-strong'}"
        >{o.label}</button>
    {/each}
</div>