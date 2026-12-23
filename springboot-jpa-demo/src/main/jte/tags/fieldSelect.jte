@import gg.jte.Content
@param String label
@param String name
@param Content options
@param String error = null
@param String hint = null
<div>
    <label for="${name}" class="field-label">${label}</label>
    <select id="${name}" name="${name}" class="field-input" aria-invalid="${error != null}" aria-describedby="${name}-note">
        ${options}
    </select>
    @if(error != null || hint != null)
        <p id="${name}-note" class="mt-1 text-sm ${error != null ? "text-urgent" : "text-ink-soft"}">${error != null ? error : hint}</p>
    @endif
</div>