@import gg.jte.Content
@param String title
@param Content content
@param String active = ""
@param String flash = null
@param String flashType = null
<!doctype html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${title} - Taskbench</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=IBM+Plex+Mono:wght@400;500&family=IBM+Plex+Sans:wght@400;500;600&family=Schibsted+Grotesk:wght@600;700;800&display=swap" rel="stylesheet">
    <link href="/js/main.css" rel="stylesheet">
</head>
<body class="bg-paper font-sans text-ink antialiased">
<a href="#main" class="sr-only rounded-md bg-ink px-3 py-2 text-paper focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-50">Skip to content</a>

<div class="min-h-screen md:grid md:grid-cols-[15rem_minmax(0,1fr)]">

    <aside class="hidden border-r border-line bg-panel md:sticky md:top-0 md:flex md:h-screen md:flex-col md:justify-between md:px-4 md:py-6">
        <div class="flex flex-col gap-8">
            <a href="/" class="flex items-center gap-2 px-3 font-display text-xl font-extrabold tracking-tight">
                <span class="size-3 rounded-[3px] bg-marker ring-1 ring-ink/20"></span>Taskbench
            </a>
            <a href="/todos/new" class="btn btn-primary">Create task</a>
            @template.tags.navbar(active = active)
        </div>
        <p class="px-3 text-sm text-ink-soft">
            Built to exercise KraftPulse.
            <a class="underline underline-offset-2 hover:text-ink" href="/kraft/pulse/">Open the dashboard</a>
        </p>
    </aside>

    <div class="min-w-0">
        <header class="border-b border-line bg-panel md:hidden">
            <details class="px-4 py-3">
                <summary class="flex cursor-pointer list-none items-center justify-between font-display text-lg font-extrabold">
                    <span class="flex items-center gap-2"><span class="size-3 rounded-[3px] bg-marker ring-1 ring-ink/20"></span>Taskbench</span>
                    <span class="text-sm font-medium text-ink-soft">Menu</span>
                </summary>
                <div class="mt-4 flex flex-col gap-4 pb-2">
                    <a href="/todos/new" class="btn btn-primary">Create task</a>
                    @template.tags.navbar(active = active)
                </div>
            </details>
        </header>

        <main id="main" class="mx-auto w-full max-w-6xl px-4 py-8 sm:px-8 md:py-10">
            @template.tags.flash(message = flash, type = flashType)
            ${content}
        </main>
    </div>
</div>
</body>
</html>
