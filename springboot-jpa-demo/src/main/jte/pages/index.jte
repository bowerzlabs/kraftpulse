@import java.util.List
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.StatsDtos.TodoStatsResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos.TodoSummaryResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.DashboardPageController.Segment
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels


@param TodoStatsResponse stats
@param List<Segment> segments
@param List<TodoSummaryResponse> overdue
@param List<TodoSummaryResponse> recent
@param String flash = null
@param String flashType = null

@template.tags.main(title = "Overview", active = "overview", flash = flash, flashType = flashType, content = @`
    @template.tags.pageHeader(
    title = "Overview",
    subtitle = stats.total() == 0 ? "Nothing here yet." : Labels.plural(stats.total(), "task", "tasks") + " in total, " + stats.overdue() + " overdue.",
    actions = @`<a href="/todos/new" class="btn btn-primary">Create task</a>`)

    @if(stats.total() == 0)
        @template.tags.emptyState(
        title = "No tasks yet",
        body = "Create your first task, or generate sample data in the query lab to fill the list.",
        actions = @`<a href="/todos/new" class="btn btn-primary">Create task</a><a href="/demo" class="btn btn-quiet">Open the query lab</a>`)
    @else
        <section aria-labelledby="status-heading" class="mb-10">
            <h2 id="status-heading" class="font-display text-lg font-bold">Where tasks stand</h2>
            <div class="mt-3 flex h-3 overflow-hidden rounded-full bg-line" role="img" aria-label="Tasks by status">
                @for(var s : segments)
                    @if(s.count() > 0)
                        <div class="${Labels.statusBar(s.status())}" style="flex: ${s.count()} 1 0%"></div>
                    @endif
                @endfor
            </div>
            <ul class="mt-3 flex flex-wrap gap-x-6 gap-y-2 text-sm">
                @for(var s : segments)
                    <li class="flex items-center gap-2">
                        <span class="size-2.5 rounded-full ${Labels.statusDot(s.status())}"></span>
                        <a class="hover:underline" href="/todos?status=${s.status().name()}">${Labels.status(s.status())}</a>
                        <span class="text-ink-soft">${s.count()} (${s.percent()}%)</span>
                    </li>
                @endfor
            </ul>
        </section>

        <div class="grid gap-10 lg:grid-cols-2">
            <section aria-labelledby="overdue-heading">
                <h2 id="overdue-heading" class="font-display text-lg font-bold">Overdue</h2>
                @if(overdue.isEmpty())
                    <p class="mt-3 text-ink-soft">Nothing is overdue.</p>
                @else
                    <ul class="mt-2 divide-y divide-line">
                        @for(var t : overdue)
                            @template.tags.taskLine(todo = t)
                        @endfor
                    </ul>
                    @if(stats.overdue() > overdue.size())
                        <p class="mt-3 text-sm text-ink-soft">and ${stats.overdue() - overdue.size()} more. <a class="underline underline-offset-2 hover:text-ink" href="/todos?sort=dueDate,asc">See tasks by due date</a>.</p>
                    @endif
                @endif
            </section>

            <section aria-labelledby="recent-heading">
                <h2 id="recent-heading" class="font-display text-lg font-bold">Recently added</h2>
                @if(recent.isEmpty())
                    <p class="mt-3 text-ink-soft">No recent tasks.</p>
                @else
                    <ul class="mt-2 divide-y divide-line">
                        @for(var t : recent)
                            @template.tags.taskLine(todo = t)
                        @endfor
                    </ul>
                @endif
            </section>
        </div>

        <div class="mt-12 grid gap-10 lg:grid-cols-2">
            <section aria-labelledby="category-heading">
                <h2 id="category-heading" class="font-display text-lg font-bold">Progress by category</h2>
                @if(stats.byCategory().isEmpty())
                    <p class="mt-3 text-ink-soft">No categories yet. <a class="underline underline-offset-2 hover:text-ink" href="/categories">Add one</a>.</p>
                @else
                    <ul class="mt-3 space-y-4">
                        @for(var c : stats.byCategory())
                            <li>
                                <div class="flex items-baseline justify-between gap-4">
                                    <span class="font-medium">${c.category()}</span>
                                    <span class="text-sm text-ink-soft">${c.completed()} of ${c.total()} done</span>
                                </div>
                                <div class="mt-1.5 h-2 overflow-hidden rounded-full bg-line">
                                    <div class="h-full rounded-full bg-done" style="width: ${Labels.percent(c.completed(), c.total())}%"></div>
                                </div>
                            </li>
                        @endfor
                    </ul>
                @endif
            </section>

            <section aria-labelledby="priority-heading">
                <h2 id="priority-heading" class="font-display text-lg font-bold">By priority</h2>
                <ul class="mt-3 divide-y divide-line">
                    @for(var p : Priority.values())
                        <li class="flex items-center justify-between py-2.5">
                            @template.tags.priorityLabel(priority = p)
                            <a class="text-sm hover:underline" href="/todos?priority=${p.name()}">${stats.byPriority().getOrDefault(p, 0L)}</a>
                        </li>
                    @endfor
                </ul>
            </section>
        </div>
    @endif
`)