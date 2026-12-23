@param String label
@param String name
@param String value = ""
@param String error = null
@param String hint = null
@param int rows = 4
<div>
    <label for="${name}" class="field-label">${label}</label>
    <textarea id="${name}" name="${name}" rows="${rows}" class="field-input"
              aria-invalid="${error != null}" aria-describedby="${name}-note">${value}</textarea>
    @if(error != null || hint != null)
        <p id="${name}-note" class="mt-1 text-sm ${error != null ? "text-urgent" : "text-ink-soft"}">${error != null ? error : hint}</p>
    @endif
</div>