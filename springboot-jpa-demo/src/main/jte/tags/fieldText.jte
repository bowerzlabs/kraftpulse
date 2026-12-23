@param String label
@param String name
@param String value = ""
@param String error = null
@param String type = "text"
@param String hint = null
@param boolean required = false
@param String list = ""
@param String placeholder = ""

<div>
    <label for="${name}" class="field-label">${label}</label>
    <input id="${name}" name="${name}" type="${type}" value="${value}" class="field-input"
           required="${required}" placeholder="${placeholder}" list="${list}"
           aria-invalid="${error != null}" aria-describedby="${name}-note">
    @if(error != null || hint != null)
        <p id="${name}-note" class="mt-1 text-sm ${error != null ? "text-urgent" : "text-ink-soft"}">${error != null ? error : hint}</p>
    @endif
</div>