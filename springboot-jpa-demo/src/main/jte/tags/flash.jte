@param String message = null
@param String type = null
@if(message != null && !message.isBlank())
    <div role="${"error".equals(type) ? "alert" : "status"}"
         class="mb-6 rounded-md border px-4 py-3 text-[15px] ${"error".equals(type) ? "border-urgent/40 bg-urgent/5 text-urgent" : "border-done/40 bg-done/5 text-done"}">
        ${message}
    </div>
@endif