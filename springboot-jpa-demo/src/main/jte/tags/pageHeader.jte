@import gg.jte.Content
@param String title
@param String subtitle = null
@param Content actions = null
<header class="mb-8 flex flex-wrap items-end justify-between gap-4">
    <div>
        <h1 class="font-display text-3xl font-bold tracking-tight">${title}</h1>
        @if(subtitle != null)
            <p class="mt-1 max-w-prose text-ink-soft">${subtitle}</p>
        @endif
    </div>
    @if(actions != null)
        <div class="flex flex-wrap items-center gap-2">${actions}</div>
    @endif
</header>
