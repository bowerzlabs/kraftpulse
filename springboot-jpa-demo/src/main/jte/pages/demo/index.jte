@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.StatsDtos.QueryDemoResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.StatsDtos.SlowQueryResponse
@param QueryDemoResponse result = null
@param SlowQueryResponse slow = null

@param int limit = 50
@param String flash = null
@param String flashType = null
@template.tags.main(title = "Query lab", active = "demo", flash = flash, flashType = flashType, content = @`
    @template.tags.pageHeader(
    title = "Query lab",
    subtitle = "Generate data, then run the same job in different ways. Open the KraftPulse dashboard afterwards to compare the queries each run made.",
    actions = @`<a href="/kraft/pulse/" class="btn btn-quiet">Open KraftPulse</a>`)

    <section aria-labelledby="data-heading" class="mb-10">
        <h2 id="data-heading" class="font-display text-lg font-bold">Sample data</h2>
        <p class="mt-1 max-w-prose text-ink-soft">Creates tasks with categories, tags and comments. Each task gets a random status, priority and due date.</p>
        <div class="mt-4 flex flex-wrap items-end gap-6">
            <form method="post" action="/demo/seed" class="flex items-end gap-3">
                <div>
                    <label for="count" class="field-label">Number of tasks</label>
                    <input id="count" name="count" type="number" min="1" max="2000" value="100" class="field-input w-32">
                </div>
                <button type="submit" class="btn btn-primary">Generate sample data</button>
            </form>
            <form method="post" action="/demo/reset" onsubmit="return confirm('Delete every task, category, tag and comment?')">
                <button type="submit" class="btn btn-danger">Delete everything</button>
            </form>
        </div>
    </section>

    <section aria-labelledby="patterns-heading" class="mb-10">
        <h2 id="patterns-heading" class="font-display text-lg font-bold">Query patterns</h2>
        <ul class="panel mt-3 divide-y divide-line">
            <li class="flex flex-wrap items-start justify-between gap-4 p-4">
                <div class="max-w-xl">
                    <p class="font-medium">One query per task</p>
                    <p class="text-ink-soft">Loads a page of tasks, then fetches the comments of each task separately. The classic N+1 pattern.</p>
                </div>
                <form method="get" action="/demo/run/n-plus-one" class="flex items-end gap-2">
                    <label class="text-sm text-ink-soft">Tasks <input name="limit" type="number" min="1" max="200" value="${limit}" class="field-input ml-1 inline-block w-24"></label>
                    <button type="submit" class="btn btn-quiet">Run</button>
                </form>
            </li>
            <li class="flex flex-wrap items-start justify-between gap-4 p-4">
                <div class="max-w-xl">
                    <p class="font-medium">One query with a join</p>
                    <p class="text-ink-soft">Fetches the same tasks and their comments together, in two queries in total.</p>
                </div>
                <form method="get" action="/demo/run/join-fetch" class="flex items-end gap-2">
                    <label class="text-sm text-ink-soft">Tasks <input name="limit" type="number" min="1" max="200" value="${limit}" class="field-input ml-1 inline-block w-24"></label>
                    <button type="submit" class="btn btn-quiet">Run</button>
                </form>
            </li>
            <li class="flex flex-wrap items-start justify-between gap-4 p-4">
                <div class="max-w-xl">
                    <p class="font-medium">One grouped count</p>
                    <p class="text-ink-soft">Counts comments per task with a single grouped query and never loads the comments themselves.</p>
                </div>
                <form method="get" action="/demo/run/aggregate" class="flex items-end gap-2">
                    <label class="text-sm text-ink-soft">Tasks <input name="limit" type="number" min="1" max="200" value="${limit}" class="field-input ml-1 inline-block w-24"></label>
                    <button type="submit" class="btn btn-quiet">Run</button>
                </form>
            </li>
            <li class="flex flex-wrap items-start justify-between gap-4 p-4">
                <div class="max-w-xl">
                    <p class="font-medium">A deliberately slow query</p>
                    <p class="text-ink-soft">Pairs every task with every other task of the same priority. It gets much slower as the data grows.</p>
                </div>
                <a href="/demo/run/slow" class="btn btn-quiet">Run</a>
            </li>
        </ul>
    </section>

    @if(result != null)
        <section id="result" aria-labelledby="result-heading">
            <h2 id="result-heading" class="font-display text-lg font-bold">Result</h2>
            <p class="mt-1 text-ink-soft">${result.strategy()}</p>
            <dl class="mt-3 flex flex-wrap gap-x-10 gap-y-2">
                <div><dt class="text-sm text-ink-soft">Tasks returned</dt><dd class="font-display text-2xl font-bold">${result.rows()}</dd></div>
                <div><dt class="text-sm text-ink-soft">Time taken</dt><dd class="font-display text-2xl font-bold">${result.elapsedMs()} ms</dd></div>
            </dl>
            @if(result.data().isEmpty())
                <p class="mt-4 text-ink-soft">No tasks to show. Generate sample data first.</p>
            @else
                <div class="panel mt-4 overflow-x-auto">
                    <table class="w-full min-w-[28rem] text-left text-[15px]">
                        <thead class="text-sm text-ink-soft">
                        <tr><th class="px-4 py-2.5 font-normal">Task</th><th class="px-4 py-2.5 text-right font-normal">Comments</th></tr>
                        </thead>
                        <tbody>
                        @for(var row : result.data().subList(0, Math.min(20, result.data().size())))
                            <tr class="border-t border-line">
                                <td class="px-4 py-2.5"><a class="hover:underline" href="/todos/${row.todoId()}">${row.title()}</a></td>
                                <td class="px-4 py-2.5 text-right">${row.commentCount()}</td>
                            </tr>
                        @endfor
                        </tbody>
                    </table>
                </div>
                @if(result.data().size() > 20)
                    <p class="mt-2 text-sm text-ink-soft">Showing the first 20 of ${result.data().size()}.</p>
                @endif
            @endif
        </section>
    @endif

    @if(slow != null)
        <section id="result" aria-labelledby="slow-heading">
            <h2 id="slow-heading" class="font-display text-lg font-bold">Result</h2>
            <p class="mt-1 text-ink-soft">${slow.strategy()}</p>
            <dl class="mt-3 flex flex-wrap gap-x-10 gap-y-2">
                <div><dt class="text-sm text-ink-soft">Pairs counted</dt><dd class="font-display text-2xl font-bold">${slow.result()}</dd></div>
                <div><dt class="text-sm text-ink-soft">Time taken</dt><dd class="font-display text-2xl font-bold">${slow.elapsedMs()} ms</dd></div>
            </dl>
        </section>
    @endif
`)