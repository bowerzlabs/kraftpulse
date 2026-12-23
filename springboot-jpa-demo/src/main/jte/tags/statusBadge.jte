@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels

@param TodoStatus status
<span class="inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-medium ${Labels.statusPill(status)}"><span class="size-1.5 rounded-full ${Labels.statusDot(status)}"></span>${Labels.status(status)}</span>