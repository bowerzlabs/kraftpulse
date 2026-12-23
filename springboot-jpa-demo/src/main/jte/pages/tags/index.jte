@import java.util.List
@import java.util.Map
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TagDtos.TagResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form.TagForm
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels
@param List<TagResponse> tags
@param TagForm form
@param Map<String, String> errors
@param String flash = null
@param String flashType = null

@template.tags.main(title = "Tags", active = "tags", flash = flash, flashType = flashType, content = @`
    @template.tags.pageHeader(title = "Tags", subtitle = "Tags are also created automatically when you type a new one on a task. A tag can only be deleted once no task uses it.")

    <form method="post" action="/tags" class="panel mb-8 grid gap-4 p-4 sm:grid-cols-[1fr_1fr_auto] sm:items-start">
        @template.tags.fieldText(label = "Name", name = "name", value = form.getName() == null ? "" : form.getName(), error = errors.get("name"), required = true)
        @template.tags.fieldText(label = "Colour", name = "color", value = form.getColor() == null ? "" : form.getColor(), error = errors.get("color"), placeholder = "#2F5DA8", hint = "Optional hex colour.")
        <div class="sm:pt-6"><button type="submit" class="btn btn-primary w-full">Add tag</button></div>
    </form>

    @if(tags.isEmpty())
        @template.tags.emptyState(title = "No tags yet", body = "Add one above, or type tags when you create a task.")
    @else
        <ul class="panel divide-y divide-line">
            @for(var t : tags)
                <li class="flex items-center justify-between gap-4 px-4 py-3">
                    <div class="flex items-center gap-3">
                        @if(Labels.safeColor(t.color()) != null)
                            <span class="size-3 rounded-full ring-1 ring-ink/20" style="background-color: ${Labels.safeColor(t.color())}"></span>
                        @else
                            <span class="size-3 rounded-full bg-line"></span>
                        @endif
                        <a href="/todos?tag=${Labels.urlEncode(t.name())}" class="font-medium hover:underline">${t.name()}</a>
                    </div>
                    <form method="post" action="/tags/${t.id()}/delete" onsubmit="return confirm('Delete this tag?')">
                        <button type="submit" class="text-sm text-ink-soft hover:text-urgent hover:underline">Delete</button>
                    </form>
                </li>
            @endfor
        </ul>
    @endif
`)