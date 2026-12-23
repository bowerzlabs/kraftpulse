@import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.ListLinks

@param int number
@param int totalPages
@param long totalElements
@param int size
@param ListLinks links

@if(totalPages > 1)
    <nav aria-label="Pages" class="mt-4 flex flex-wrap items-center justify-between gap-3 text-sm">
        <p class="text-ink-soft">Showing ${number * size + 1} to ${Math.min((long) (number + 1) * size, totalElements)} of ${totalElements}</p>
        <div class="flex items-center gap-1">
            @if(number > 0)
                <a class="btn btn-quiet" href="${links.page(number - 1)}">Previous</a>
            @endif
            @for(var p : links.window(number, totalPages))
                <a href="${links.page(p)}"
                   class="inline-flex size-9 items-center justify-center rounded-md border text-sm ${p == number ? "border-ink bg-ink text-paper" : "border-line bg-panel hover:border-ink/40"}"
                   aria-current="${p == number ? "page" : "false"}">${p + 1}</a>
            @endfor
            @if(number < totalPages - 1)
                <a class="btn btn-quiet" href="${links.page(number + 1)}">Next</a>
            @endif
        </div>
    </nav>
@endif