@import java.util.Map
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos.TodoResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form.CommentForm
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels
@param TodoResponse todo
@param CommentForm commentForm
@param Map<String, String> commentErrors
@param String flash = null
@param String flashType = null

@template.tags.main(title = todo.title(), active = "todos", flash = flash, flashType = flashType, content = @`
    <p class="mb-4 text-sm"><a class="text-ink-soft hover:text-ink hover:underline" href="/todos">Back to tasks</a></p>

    <header class="mb-8 flex flex-wrap items-start justify-between gap-4">
        <div class="min-w-0">
            <div class="flex flex-wrap items-center gap-3">
                @template.tags.statusBadge(status = todo.status())
                @template.tags.priorityLabel(priority = todo.priority())
            </div>
            <h1 class="mt-3 break-words font-display text-3xl font-bold tracking-tight">${todo.title()}</h1>
        </div>
        <div class="flex flex-wrap items-center gap-2">
            @for(var t : Labels.transitions(todo.status()))
                <form method="post" action="/todos/${todo.id()}/status">
                    <input type="hidden" name="status" value="${t.to().name()}">
                    <button type="submit" class="${t.primary() ? "btn btn-primary" : "btn btn-quiet"}">${t.label()}</button>
                </form>
            @endfor
            <a href="/todos/${todo.id()}/edit" class="btn btn-quiet">Edit</a>
            <form method="post" action="/todos/${todo.id()}/delete" onsubmit="return confirm('Delete this task? This cannot be undone.')">
                <button type="submit" class="btn btn-danger">Delete task</button>
            </form>
        </div>
    </header>

    <div class="grid gap-10 lg:grid-cols-[minmax(0,1fr)_18rem]">
        <div class="min-w-0 space-y-10">
            <section aria-labelledby="description-heading">
                <h2 id="description-heading" class="font-display text-lg font-bold">Description</h2>
                @if(todo.description() == null || todo.description().isBlank())
                    <p class="mt-2 text-ink-soft">No description. <a class="underline underline-offset-2 hover:text-ink" href="/todos/${todo.id()}/edit">Add one</a>.</p>
                @else
                    <p class="mt-2 max-w-prose whitespace-pre-line leading-relaxed">${todo.description()}</p>
                @endif
            </section>

            <section id="comments" aria-labelledby="comments-heading">
                <h2 id="comments-heading" class="font-display text-lg font-bold">Comments (${todo.comments().size()})</h2>

                @if(todo.comments().isEmpty())
                    <p class="mt-2 text-ink-soft">No comments yet. Add the first one below.</p>
                @else
                    <ul class="mt-2 divide-y divide-line">
                        @for(var c : todo.comments())
                            <li class="py-4">
                                <div class="flex items-baseline justify-between gap-4">
                                    <p class="font-medium">${c.author()}</p>
                                    <div class="flex items-center gap-4 text-sm text-ink-soft">
                                        <time title="${Labels.dateTime(c.createdAt())}">${Labels.ago(c.createdAt())}</time>
                                        <form method="post" action="/todos/${todo.id()}/comments/${c.id()}/delete" onsubmit="return confirm('Delete this comment?')">
                                            <button type="submit" class="hover:text-urgent hover:underline">Delete</button>
                                        </form>
                                    </div>
                                </div>
                                <p class="mt-1 max-w-prose whitespace-pre-line">${c.content()}</p>
                            </li>
                        @endfor
                    </ul>
                @endif

                <form method="post" action="/todos/${todo.id()}/comments" class="mt-6 max-w-xl space-y-4">
                    @template.tags.fieldText(label = "Your name", name = "author", value = commentForm.getAuthor() == null ? "" : commentForm.getAuthor(), error = commentErrors.get("author"))
                    @template.tags.fieldTextarea(label = "Comment", name = "content", value = commentForm.getContent() == null ? "" : commentForm.getContent(), error = commentErrors.get("content"), rows = 3)
                    <button type="submit" class="btn btn-primary">Add comment</button>
                </form>
            </section>
        </div>

        <aside aria-labelledby="details-heading">
            <h2 id="details-heading" class="font-display text-lg font-bold">Details</h2>
            <dl class="mt-2 divide-y divide-line text-[15px]">
                <div class="py-3">
                    <dt class="text-sm text-ink-soft">Due</dt>
                    <dd class="${Labels.dueClass(todo.dueDate(), todo.status())}">${Labels.dueText(todo.dueDate(), todo.status())}</dd>
                </div>
                <div class="py-3">
                    <dt class="text-sm text-ink-soft">Category</dt>
                    <dd>${todo.category() == null ? "None" : todo.category().name()}</dd>
                </div>
                <div class="py-3">
                    <dt class="text-sm text-ink-soft">Tags</dt>
                    <dd>
                        @if(todo.tags().isEmpty())
                            None
                        @else
                            <span class="flex flex-wrap gap-1.5">
                                @for(var tag : todo.tags())
                                    <a href="/todos?tag=${Labels.urlEncode(tag)}" class="rounded bg-ink/5 px-1.5 py-0.5 text-sm text-ink-soft hover:bg-ink/10">${tag}</a>
                                @endfor
                            </span>
                        @endif
                    </dd>
                </div>
                <div class="py-3">
                    <dt class="text-sm text-ink-soft">Added</dt>
                    <dd>${Labels.dateTime(todo.createdAt())}</dd>
                </div>
                <div class="py-3">
                    <dt class="text-sm text-ink-soft">Last changed</dt>
                    <dd>${Labels.dateTime(todo.updatedAt())}</dd>
                </div>
                @if(todo.completedAt() != null)
                    <div class="py-3">
                        <dt class="text-sm text-ink-soft">Completed</dt>
                        <dd>${Labels.dateTime(todo.completedAt())}</dd>
                    </div>
                @endif
            </dl>
        </aside>
    </div>
`)