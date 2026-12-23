<script lang="ts">
    import { location } from 'svelte-spa-router'
    import { LayoutDashboard, Globe, Briefcase, AlertTriangle, Database, Send, Settings, ChevronsUpDown } from 'lucide-svelte'
    import type { ApplicationDetails } from '../api/kraftpulse'

    export let application: ApplicationDetails | null = null
    export let loading = false
    export let error: string | null = null
    export let open = false
    export let onClose: () => void = () => {}

    const top = [{ label: 'Dashboard', path: '/', icon: LayoutDashboard }]

    // Every path here must exist in src/routes.ts
    const groups = [
        {
            title: 'Activity',
            items: [
                { label: 'Requests', path: '/requests', icon: Globe },
                { label: 'Jobs', path: '/scheduled', icon: Briefcase },
                { label: 'Exceptions', path: '/exceptions', icon: AlertTriangle },
                { label: 'Queries', path: '/queries', icon: Database },
                { label: 'Outgoing Requests', path: '/outbound', icon: Send }
            ]
        }
    ]
    const bottom = [{ label: 'Settings', path: '/settings', icon: Settings }]

    $: appName = application?.appName ?? 'KraftPulse'
    const isActive = (path: string, current: string) => (path === '/' ? current === '/' : current.startsWith(path))
</script>

{#if open}
    <button class="fixed inset-0 z-30 bg-black/60 lg:hidden" aria-label="Close navigation" on:click={onClose}></button>
{/if}

<aside
    class="fixed inset-y-0 left-0 z-40 flex w-64 shrink-0 -translate-x-full flex-col border-r border-border-subtle bg-bg-chrome transition-transform lg:static lg:translate-x-0 {open ? 'translate-x-0' : ''}"
>
    <div class="flex items-center gap-3 px-4 py-4">
        <div class="flex h-9 w-9 items-center justify-center rounded-sm bg-brand-primary/15 text-sm font-bold text-brand-text">
            {appName.slice(0, 1).toUpperCase()}
        </div>
        <div class="min-w-0 flex-1">
            <p class="truncate text-sm font-semibold text-text-strong">{loading ? 'Loading…' : appName}</p>
            <p class="truncate text-xs text-text-muted">All environments</p>
        </div>
        <ChevronsUpDown class="h-4 w-4 text-text-muted" />
    </div>

    <nav class="flex-1 space-y-6 overflow-y-auto px-3 py-2 text-sm">
        <ul class="space-y-1">
            {#each top as item}
                {@const active = isActive(item.path, $location)}
                <li>
                    <a href={`#${item.path}`} on:click={onClose}
                        class="flex items-center gap-3 rounded-sm border px-3 py-2 transition-colors {active ? 'border-dashed border-brand-primary/60 bg-brand-primary/10 font-mono text-brand-text' : 'border-transparent text-text-main hover:bg-white/5'}">
                        <svelte:component this={item.icon} class="h-[18px] w-[18px]" />{item.label}
                    </a>
                </li>
            {/each}
        </ul>

        {#each groups as group}
            <div>
                <p class="mb-2 px-3 text-xs font-semibold text-text-faint">{group.title}</p>
                <ul class="space-y-0.5">
                    {#each group.items as item}
                        {@const active = isActive(item.path, $location)}
                        <li>
                            <a href={`#${item.path}`} on:click={onClose}
                                class="flex items-center gap-3 rounded-sm border px-3 py-2 transition-colors {active ? 'border-dashed border-brand-primary/60 bg-brand-primary/10 font-mono text-brand-text' : 'border-transparent text-text-main hover:bg-white/5'}">
                                <svelte:component this={item.icon} class="h-[18px] w-[18px]" />{item.label}
                            </a>
                        </li>
                    {/each}
                </ul>
            </div>
        {/each}

        <ul class="space-y-0.5 pt-2">
            {#each bottom as item}
                <li>
                    <a href={`#${item.path}`} on:click={onClose}
                        class="flex items-center gap-3 rounded-sm px-3 py-2 text-text-main transition-colors hover:bg-white/5">
                        <svelte:component this={item.icon} class="h-[18px] w-[18px]" />{item.label}
                    </a>
                </li>
            {/each}
        </ul>
    </nav>

    <div class="border-t border-border-subtle px-4 py-3 font-mono text-xs">
        {#if error}
            <p class="flex items-center gap-2 text-red-400"><span class="h-2 w-2 rounded-full bg-red-500"></span>Agent unreachable</p>
        {:else}
            <p class="flex items-center gap-2 text-text-muted">
                <span class="h-2 w-2 rounded-full bg-emerald-500"></span>
                Connected{application ? ` · ${application.freeMemoryMb} MB heap free` : ''}
            </p>
        {/if}
    </div>
</aside>