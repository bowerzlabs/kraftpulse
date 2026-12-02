<script lang="ts">
    import { createEventDispatcher } from 'svelte'
    import { ChevronLeft, ChevronRight } from 'lucide-svelte'

    export let page: number
    export let size: number
    export let total: number
    export let pages: number

    const dispatch = createEventDispatcher<{ change: number }>()

    $: first = total === 0 ? 0 : (page - 1) * size + 1
    $: last = Math.min(page * size, total)
    const btn = 'kp-btn'
</script>

<footer class="flex flex-wrap items-center justify-between gap-3 border-t border-border-subtle px-5 py-3">
    <p class="font-mono text-xs text-text-faint">{first}–{last} of {total}</p>
    <div class="flex items-center gap-2">
        <button class={btn} disabled={page <= 1} on:click={() => dispatch('change', Math.max(1, page - 1))}>
            <ChevronLeft class="h-4 w-4" />Prev
        </button>
        <span class="font-mono text-xs text-text-muted">Page {page} of {pages}</span>
        <button class={btn} disabled={page >= pages} on:click={() => dispatch('change', Math.min(pages, page + 1))}>
            Next<ChevronRight class="h-4 w-4" />
        </button>
    </div>
</footer>