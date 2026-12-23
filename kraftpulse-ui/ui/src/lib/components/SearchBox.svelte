<script lang="ts">
    import { Search } from 'lucide-svelte'

    export let value = ''
    export let placeholder = 'Search…'
</script>

<div class="relative min-w-[220px] flex-1 sm:max-w-sm">
    <Search class="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-text-faint" />
    <input
        type="search"
        bind:value
        on:input
        {placeholder}
        aria-label={placeholder}
        class="kp-input w-full pl-9 pr-3"
    />
</div>