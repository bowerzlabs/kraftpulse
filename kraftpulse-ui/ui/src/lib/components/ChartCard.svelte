<script lang="ts">
    import { ArrowUpRight } from 'lucide-svelte'

    export let title: string
    export let value: string
    export let legend: { label: string; color: string; value: string }[] = []
    export let from: string | null = null
    export let to: string | null = null
    export let nested = false
    /** When set, the title becomes a link to the page with the full list. */
    export let href: string | null = null
</script>

<section class="rounded-sm border border-[#262626] p-5 {nested ? 'bg-[#101010]' : 'bg-[#141414]'}">
    <header class="flex items-start justify-between gap-4">
        <div class="min-w-0">
            <p class="text-[13px] font-semibold uppercase tracking-wide text-neutral-400">
                {#if href}
                    <a {href} class="group inline-flex items-center gap-1 hover:text-white focus-visible:text-white">
                        {title}
                        <ArrowUpRight class="h-3.5 w-3.5 opacity-40 transition-opacity group-hover:opacity-100" />
                    </a>
                {:else}
                    {title}
                {/if}
            </p>
            <p class="mt-1 font-mono text-[26px] font-semibold leading-none text-white">{value}</p>
        </div>
        <dl class="flex shrink-0 gap-5">
            {#each legend as item}
                <div class="text-right">
                    <dt class="flex items-center justify-end gap-1.5 text-xs text-neutral-400">
                        <span class="h-2 w-2 rounded-[2px]" style="background:{item.color}"></span>{item.label}
                    </dt>
                    <dd class="mt-1 font-mono text-[26px] font-semibold leading-none text-white">{item.value}</dd>
                </div>
            {/each}
        </dl>
    </header>

    <div class="mt-5"><slot /></div>

    {#if from && to}
        <footer class="mt-4 flex justify-between gap-2 font-mono text-xs text-neutral-500">
            <span>{from}</span><span>{to}</span>
        </footer>
    {/if}
</section>