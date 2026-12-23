@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority
@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Labels
@param Priority priority
<span class="inline-flex items-center gap-1.5 text-sm ${Labels.priorityText(priority)}"><span class="h-3.5 w-1 rounded-sm ${Labels.prioritySpine(priority)}"></span>${Labels.priority(priority)}</span>