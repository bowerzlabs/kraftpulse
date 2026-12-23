@import java.util.List
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.PageResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryDtos.CategoryResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TagDtos.TagResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos.TodoFilter
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos.TodoSummaryResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.ListLinks
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Sorts

@param PageResponse<TodoSummaryResponse> page
@param TodoFilter filter
@param List<CategoryResponse> categories
@param List<TagResponse> tags
@param ListLinks links

@param String flash = null
@param String flashType = null
@template.tags.main(title = "Tasks", active = "todos", flash = flash, flashType = flashType, content = @`
    @template.tags.pageHeader(
    title = "Tasks",
    subtitle = links.hasFilters() ? "Showing tasks that match your filters." : "Everything you are tracking.",
    actions = @`<a href="/todos/new" class="btn btn-primary">Create task</a>`)

    <form method="get" action="/todos" class="panel mb-6 grid gap-4 p-4 sm:grid-cols-2 lg:grid-cols-6">
        <div class="sm:col-span-2 lg:col-span-2">
            <label for="q" class="field-label">Search</label>
            <input id="q" name="q" type="search" value="${filter.q()}" placeholder="Title or description" class="field-input">
        </div>
        <div>
            <label for="status" class="field-label">Status</label>
            <select id="status" name="status" class="field-input">
                <option value="">Any status</option>
                @for(var s : TodoStatus.values())
                    <option value="${s.name()}" selected="${s == filter.status()}">${Labels.status(s)}</option>
                @endfor
            </select>
        </div>
        <div>
            <label for="priority" class="field-label">Priority</label>
            <select id="priority" name="priority" class="field-input">
                <option value="">Any priority</option>
                @for(var p : Priority.values())
                    <option value="${p.name()}" selected="${p == filter.priority()}">${Labels.priority(p)}</option>
                @endfor
            </select>
        </div>
        <div>
            <label for="categoryId" class="field-label">Category</label>
            <select id="categoryId" name="categoryId" class="field-input">
                <option value="">Any category</option>
                @for(var c : categories)
                    <option value="${c.id()}" selected="${c.id().equals(filter.categoryId())}">${c.name()}</option>
                @endfor
            </select>
        </div>
        <div>
            <label for="tag" class="field-label">Tag</label>
            <input id="tag" name="tag" type="text" value="${filter.tag()}" list="tag-options" class="field-input">
            <datalist id="tag-options">
                @for(var t : tags)
                    <option value="${t.name()}"></option>
                @endfor
            </datalist>
        </div>
        <div>
            <label for="dueBefore" class="field-label">Due before</label>
            <input id="dueBefore" name="dueBefore" type="date" value="${filter.dueBefore() == null ? "" : filter.dueBefore().toString()}" class="field-input">
        </div>
        <div>
            <label for="sort" class="field-label">Order</label>
            <select id="sort" name="sort" class="field-input">
                @for(var o : Sorts.OPTIONS)
                    <option value="${o.value()}" selected="${o.value().equals(links.sortValue())}">${o.label()}</option>
                @endfor
            </select>
        </div>
        <input type="hidden" name="size" value="${links.size()}">
        <div class="flex items-end gap-2 sm:col-span-2 lg:col-span-6">
            <button type="submit" class="btn btn-primary">Apply filters</button>
            @if(links.hasFilters())
                <a href="/todos" class="btn btn-quiet">Clear filters</a>
            @endif
        </div>
    </form>

    @if(page.content().isEmpty())
        @if(links.hasFilters())
            @template.tags.emptyState(
            title = "No tasks match these filters",
            body = "Try a broader search, or clear the filters to see every task.",
            actions = @`<a href="/todos" class="btn btn-primary">Clear filters</a>`)
        @else
            @template.tags.emptyState(
            title = "No tasks yet",
            body = "Create a task, or generate sample data in the query lab.",
            actions = @`<a href="/todos/new" class="btn btn-primary">Create task</a><a href="/demo" class="btn btn-quiet">Open the query lab</a>`)
        @endif
    @else
        <div class="panel overflow-hidden">
            <div class="flex flex-wrap items-center justify-between gap-3 border-b border-line px-4 py-3">
                <p class="text-sm text-ink-soft">${Labels.plural(page.totalElements(), "task", "tasks")}</p>
                <form id="bulk" method="post" action="/todos/bulk-complete">
                    <input type="hidden" name="returnTo" value="${links.current()}">
                    <button type="submit" class="btn btn-quiet">Mark selected as done</button>
                </form>
            </div>
            <div class="overflow-x-auto">
                <table class="w-full min-w-[46rem] text-left text-[15px]">
                    <thead class="text-sm text-ink-soft">
                    <tr>
                        <th class="w-12 py-2.5 pl-4 pr-2 font-normal">
                            <input id="select-all" type="checkbox" class="size-4 accent-ink" aria-label="Select every task on this page">
                        </th>
                        <th class="w-10 px-2 py-2.5 font-normal"><span class="sr-only">Done</span></th>
                        <th class="px-2 py-2.5 font-normal">Task</th>
                        <th class="px-2 py-2.5 font-normal">Category</th>
                        <th class="px-2 py-2.5 font-normal">Due</th>
                        <th class="px-2 py-2.5 font-normal">Status</th>
                        <th class="px-4 py-2.5 font-normal"><span class="sr-only">Actions</span></th>
                    </tr>
                    </thead>
                    <tbody>
                    @for(var todo : page.content())
                        <tr class="border-t border-line align-top">
                            <td class="relative py-3.5 pl-4 pr-2">
                                <span class="absolute inset-y-0 left-0 w-1 ${Labels.prioritySpine(todo.priority())}" title="${Labels.priority(todo.priority())} priority"></span>
                                <input type="checkbox" name="ids" value="${todo.id()}" form="bulk" class="size-4 accent-ink" aria-label="Select ${todo.title()}">
                            </td>
                            <td class="px-2 py-3">
                                <form method="post" action="/todos/${todo.id()}/status">
                                    <input type="hidden" name="status" value="${todo.status() == TodoStatus.DONE || todo.status() == TodoStatus.ARCHIVED ? "OPEN" : "DONE"}">
                                    <input type="hidden" name="returnTo" value="${links.current()}">
                                    <button type="submit"
                                            class="grid size-6 place-items-center rounded-full border-2 ${todo.status() == TodoStatus.DONE ? "border-done bg-done text-white" : "border-ink/30 text-transparent hover:border-done"}"
                                            aria-label="${todo.status() == TodoStatus.DONE || todo.status() == TodoStatus.ARCHIVED ? "Reopen task" : "Mark task as done"}">
                                        <svg viewBox="0 0 16 16" class="size-3.5" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3.5 8.5l3 3 6-7"/></svg>
                                    </button>
                                </form>
                            </td>
                            <td class="px-2 py-3.5">
                                <a href="/todos/${todo.id()}" class="font-medium hover:underline ${todo.status() == TodoStatus.DONE || todo.status() == TodoStatus.ARCHIVED ? "text-ink-soft line-through" : ""}">${todo.title()}</a>
                                @if(!todo.tags().isEmpty())
                                    <div class="mt-1 flex flex-wrap gap-1.5">
                                        @for(var tag : todo.tags())
                                            <a href="/todos?tag=${Labels.urlEncode(tag)}" class="rounded bg-ink/5 px-1.5 py-0.5 text-xs text-ink-soft hover:bg-ink/10">${tag}</a>
                                        @endfor
                                    </div>
                                @endif
                            </td>
                            <td class="px-2 py-3.5 text-ink-soft">${todo.category() == null ? "None" : todo.category()}</td>
                            <td class="px-2 py-3.5 text-sm ${Labels.dueClass(todo.dueDate(), todo.status())}">${Labels.dueText(todo.dueDate(), todo.status())}</td>
                            <td class="px-2 py-3.5">@template.tags.statusBadge(status = todo.status())</td>
                            <td class="px-4 py-3.5">
                                <div class="flex items-center justify-end gap-4 text-sm">
                                    <a href="/todos/${todo.id()}/edit" class="text-ink-soft hover:text-ink hover:underline">Edit</a>
                                    <form method="post" action="/todos/${todo.id()}/delete" onsubmit="return confirm('Delete this task? This cannot be undone.')">
                                        <button type="submit" class="text-ink-soft hover:text-urgent hover:underline">Delete</button>
                                    </form>
                                </div>
                            </td>
                        </tr>
                    @endfor
                    </tbody>
                </table>
            </div>
        </div>

        @template.tags.pagination(number = page.page(), totalPages = page.totalPages(), totalElements = page.totalElements(), size = page.size(), links = links)

        <script>
            (function () {
                var all = document.getElementById('select-all');
                if (!all) return;
                all.addEventListener('change', function () {
                    document.querySelectorAll('input[name="ids"]').forEach(function (box) { box.checked = all.checked; });
                });
            })();
        </script>
    @endif
`)