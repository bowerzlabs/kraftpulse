
<script lang="ts">
    import type { ApplicationDetails } from '../api/kraftpulse'
    import AppBrand from './AppBrand.svelte'
    import SidebarNav from './SidebarNav.svelte'

    export let application: ApplicationDetails | null = null
    export let loading = false
    export let error: string | null = null
    export let open = false
    export let onClose: () => void = () => {}
</script>

{#if open}
    <!-- svelte-ignore a11y_click_events_have_key_events, a11y_no_static_element_interactions -->
    <div
        class="fixed inset-0 z-40 bg-overlay backdrop-blur-sm lg:hidden"
        on:click={onClose}
    ></div>
{/if}

<aside
    class="
        fixed inset-y-0 left-0 z-50
        flex h-screen w-72 shrink-0 flex-col
        overflow-hidden border-r border-border-subtle
        bg-bg-chrome text-text-main
        transition-transform duration-300 ease-in-out
        lg:sticky lg:top-0 lg:h-screen lg:w-64
        ${open ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'}
    "
>
 
    <!-- Mobile drawer header -->
    <div class="flex shrink-0 items-center justify-between border-b border-border-subtle px-4 py-3 lg:hidden">
        <span class="kp-eyebrow">Navigation menu</span>

        <button
            type="button"
            on:click={onClose}
            class="kp-btn"
            aria-label="Close navigation"
        >
            ✕ Close
        </button>
    </div>

    <!-- Navigation -->
    <div class="min-h-0 flex-1 overflow-y-auto overscroll-contain py-3">
        <SidebarNav onNavigate={onClose} />
    </div>

    <!-- Application footer -->
    <div class="shrink-0 border-t border-border-subtle bg-bg-chrome px-4 py-3">
        {#if loading}
            <div class="text-xs text-text-faint">Loading application...</div>
        {:else if error}
            <div class="text-xs text-danger">{error}</div>
        {:else if application}
            <div class="truncate text-xs font-medium text-text-main">
                {application.appName}
            </div>
            <div class="mt-1 truncate font-mono text-[10px] text-text-faint">
                KraftPulse {application.kraftPulseVersion}
            </div>
        {:else}
            <div class="text-xs text-text-faint">KraftPulse</div>
        {/if}
    </div>
</aside>
