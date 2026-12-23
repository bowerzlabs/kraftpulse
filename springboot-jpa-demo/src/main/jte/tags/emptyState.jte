@import gg.jte.Content
@param String title
@param String body
@param Content actions = null
<div class="rounded-lg border border-dashed border-line bg-panel px-6 py-12 text-center">
    <h2 class="font-display text-xl font-bold">${title}</h2>
    <p class="mx-auto mt-2 max-w-md text-ink-soft">${body}</p>
    @if(actions != null)
        <div class="mt-5 flex flex-wrap items-center justify-center gap-2">${actions}</div>
    @endif
</div>