<script lang="ts">
    export let title: string
    export let meta = ''
</script>

<div class="min-h-full bg-bg-main text-text-main">
    <div class="sticky top-0 z-10 flex min-h-[53px] flex-wrap items-center justify-between gap-3 border-b border-border-subtle bg-bg-chrome/95 px-5 py-2 backdrop-blur">
        <h1 class="text-[15px] font-medium text-text-strong">{title}</h1>
        <div class="flex flex-wrap items-center gap-2">
            {#if meta}<p class="font-mono text-xs text-text-faint">{meta}</p>{/if}
            <slot name="toolbar" />
        </div>
    </div>
    <div class="mx-auto w-full max-w-[1600px] space-y-5 px-5 py-8 sm:px-8">
        <slot />
    </div>
</div>