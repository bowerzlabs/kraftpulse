@import java.util.List
@import java.util.Map
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryDtos.CategoryResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TagDtos.TagResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form.TodoForm
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels
@param TodoForm form
@param Map<String, String> errors
@param List<CategoryResponse> categories
@param List<TagResponse> tags
@param String heading
@param String action
@param String submitLabel
@param Long todoId = null
@param String flash = null
@param String flashType = null

@template.tags.main(title = heading, active = "todos", flash = flash, flashType = flashType, content = @`
    @template.tags.pageHeader(title = heading)

    <form method="post" action="${action}" class="max-w-2xl space-y-6">
        @if(!errors.isEmpty())
            <div role="alert" class="rounded-md border border-urgent/40 bg-urgent/5 px-4 py-3 text-urgent">
                Fix the highlighted fields, then try again.
            </div>
        @endif

        @template.tags.fieldText(label = "Title", name = "title", value = form.getTitle() == null ? "" : form.getTitle(), error = errors.get("title"), required = true)

        @template.tags.fieldTextarea(label = "Description", name = "description", value = form.getDescription() == null ? "" : form.getDescription(), error = errors.get("description"), hint = "Optional. Add anything that helps you pick the task up later.")

        <div class="grid gap-6 sm:grid-cols-2">
            @if(todoId != null)
                @template.tags.fieldSelect(label = "Status", name = "status", error = errors.get("status"), options = @`
                    @for(var s : TodoStatus.values())
                        <option value="${s.name()}" selected="${s == form.getStatus()}">${Labels.status(s)}</option>
                    @endfor
                `)
            @endif

            @template.tags.fieldSelect(label = "Priority", name = "priority", error = errors.get("priority"), options = @`
                @for(var p : Priority.values())
                    <option value="${p.name()}" selected="${p == form.getPriority()}">${Labels.priority(p)}</option>
                @endfor
            `)

            @template.tags.fieldText(label = "Due date", name = "dueDate", type = "date", value = form.getDueDate() == null ? "" : form.getDueDate().toString(), error = errors.get("dueDate"))

            @template.tags.fieldSelect(label = "Category", name = "categoryId", error = errors.get("categoryId"), options = @`
                <option value="">No category</option>
                @for(var c : categories)
                    <option value="${c.id()}" selected="${c.id().equals(form.getCategoryId())}">${c.name()}</option>
                @endfor
            `)
        </div>

        @template.tags.fieldText(label = "Tags", name = "tags", value = form.getTags() == null ? "" : form.getTags(), error = errors.get("tags"), hint = "Separate tags with commas. New tags are created for you.", list = "tag-options")
        <datalist id="tag-options">
            @for(var t : tags)
                <option value="${t.name()}"></option>
            @endfor
        </datalist>

        <div class="flex items-center gap-3 pt-2">
            <button type="submit" class="btn btn-primary">${submitLabel}</button>
            <a href="${todoId == null ? "/todos" : "/todos/" + todoId}" class="btn btn-quiet">Cancel</a>
        </div>
    </form>
`)