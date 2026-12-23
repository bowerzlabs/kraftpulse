@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Nav

@param String active = ""
<nav aria-label="Main" class="flex flex-col gap-0.5">
    @for(var item : Nav.items())
        <a href="${item.href()}"
           class="flex items-center rounded-md px-3 py-2 text-[15px] ${item.key().equals(active) ? "bg-marker font-semibold text-ink" : "text-ink-soft hover:bg-ink/5 hover:text-ink"}"
           aria-current="${item.key().equals(active) ? "page" : "false"}">${item.label()}</a>
    @endfor
</nav>