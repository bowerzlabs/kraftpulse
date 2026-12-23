@import java.util.List
@import java.util.Map
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryDtos.CategoryResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryProgress
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form.CategoryForm
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels

@param List<CategoryResponse> categories
@param Map<String, CategoryProgress> progress
@param CategoryForm form
@param Map<String, String> errors
@param String flash = null
@param String flashType = null
@template.tags.main(title = "Categories", active = "categories", flash = flash, flashType = flashType, content = @`
    @template.tags.pageHeader(title = "Categories", subtitle = "Group tasks by area. A category can only be deleted once it has no tasks.")

    <form method="post" action="/categories" class="panel mb-8 grid gap-4 p-4 sm:grid-cols-[1fr_1.5fr_auto] sm:items-start">
        @template.tags.fieldText(label = "Name", name = "name", value = form.getName() == null ? "" : form.getName(), error = errors.get("name"), required = true)
        @template.tags.fieldText(label = "Description", name = "description", value = form.getDescription() == null ? "" : form.getDescription(), error = errors.get("description"), hint = "Optional.")
        <div class="sm:pt-6"><button type="submit" class="btn btn-primary w-full">Add category</button></div>
    </form>

    @if(categories.isEmpty())
        @template.tags.emptyState(title = "No categories yet", body = "Add one above, then pick it when you create a task.")
    @else
        <ul class="panel divide-y divide-line">
            @for(var c : categories)
                !{var stat = progress.get(c.name());}
                <li class="p-4">
                    <div class="flex flex-wrap items-start justify-between gap-4">
                        <div class="min-w-0">
                            <p class="font-display text-lg font-bold">${c.name()}</p>
                            @if(c.description() != null && !c.description().isBlank())
                                <p class="text-ink-soft">${c.description()}</p>
                            @endif
                        </div>
                        <div class="flex items-center gap-4 text-sm">
                            <a href="/todos?categoryId=${c.id()}" class="text-ink-soft hover:text-ink hover:underline">View tasks</a>
                            <form method="post" action="/categories/${c.id()}/delete" onsubmit="return confirm('Delete this category?')">
                                <button type="submit" class="text-ink-soft hover:text-urgent hover:underline">Delete</button>
                            </form>
                        </div>
                    </div>

                    @if(stat != null && stat.total() > 0)
                        <div class="mt-3 max-w-md">
                            <p class="text-sm text-ink-soft">${stat.completed()} of ${Labels.plural(stat.total(), "task", "tasks")} done</p>
                            <div class="mt-1.5 h-2 overflow-hidden rounded-full bg-line">
                                <div class="h-full rounded-full bg-done" style="width: ${Labels.percent(stat.completed(), stat.total())}%"></div>
                            </div>
                        </div>
                    @else
                        <p class="mt-3 text-sm text-ink-soft">No tasks in this category yet.</p>
                    @endif

                    <details class="mt-3">
                        <summary class="cursor-pointer text-sm text-ink-soft hover:text-ink">Edit details</summary>
                        <form method="post" action="/categories/${c.id()}" class="mt-3 grid max-w-2xl gap-3 sm:grid-cols-[1fr_1.5fr_auto]">
                            <input name="name" value="${c.name()}" aria-label="Name" class="field-input" required>
                            <input name="description" value="${c.description() == null ? "" : c.description()}" aria-label="Description" class="field-input">
                            <button type="submit" class="btn btn-quiet">Save changes</button>
                        </form>
                    </details>
                </li>
            @endfor
        </ul>
    @endif
`)