<script lang="ts">
    import { ArrowUpRight } from 'lucide-svelte'

    export let title: string
    export let subtitle = ''
    export let href: string | null = null
    export let linkLabel = 'View all'
    export let icon: any = null
    export let empty = false
    export let emptyText = 'Nothing to show for this period.'
</script>

<section class="rounded-sm border border-[#262626] bg-[#141414]">
    <header class="flex items-center justify-between gap-3 px-5 py-4">
        <div class="flex min-w-0 items-center gap-3">
            {#if icon}<svelte:component this={icon} class="h-5 w-5 shrink-0 text-neutral-400" />{/if}
            <h3 class="shrink-0 text-base font-semibold text-white">{title}</h3>
            {#if subtitle}<span class="truncate text-sm text-neutral-500">{subtitle}</span>{/if}
        </div>
        {#if href}
            <a {href} class="inline-flex shrink-0 items-center gap-1 text-sm text-neutral-400 hover:text-emerald-400 focus-visible:text-emerald-400">
                {linkLabel}<ArrowUpRight class="h-4 w-4" />
            </a>
        {/if}
    </header>

    {#if empty}
        <p class="px-5 pb-8 pt-2 text-center font-mono text-xs text-neutral-500">{emptyText}</p>
    {:else}
        <div class="px-3 pb-3"><slot /></div>
    {/if}
</section>