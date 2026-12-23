@param String message = "That page does not exist."
@param String flash = null
@param String flashType = null

@template.tags.main(title = "Not found", flash = flash, flashType = flashType, content = @`
    @template.tags.emptyState(
    title = "We can't find that",
    body = message,
    actions = @`<a href="/todos" class="btn btn-primary">Go to tasks</a>`)
`)