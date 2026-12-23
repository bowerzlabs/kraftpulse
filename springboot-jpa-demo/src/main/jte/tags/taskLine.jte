@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos.TodoSummaryResponse
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels

@param TodoSummaryResponse todo
<li class="relative flex items-start justify-between gap-4 py-3 pl-4">
    <span class="absolute inset-y-3 left-0 w-1 rounded-sm ${Labels.prioritySpine(todo.priority())}"></span>
    <div class="min-w-0">
        <a class="font-medium hover:underline" href="/todos/${todo.id()}">${todo.title()}</a>
        <p class="text-sm ${Labels.dueClass(todo.dueDate(), todo.status())}">${Labels.dueText(todo.dueDate(), todo.status())}</p>
    </div>
    @template.tags.statusBadge(status = todo.status())
</li>