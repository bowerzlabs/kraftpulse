<script lang="ts">
  import { ArrowLeft, Copy, Check, RefreshCw } from 'lucide-svelte'
  import { getExceptionEvent, type ExceptionEventDetail } from '../../api/kraftpulse'
  import PageShell from '../../components/PageShell.svelte'
  import { ago, enc } from '../../api/format'

  interface Props {
    exceptionId?: string
    params?: { id?: string; exceptionId?: string }
  }

  let { exceptionId, params }: Props = $props()

  let resolvedId = $derived(exceptionId ?? params?.exceptionId ?? params?.id ?? '')

  let detail = $state<ExceptionEventDetail | null>(null)
  let loading = $state(false)
  let error = $state<string | null>(null)
  let copied = $state(false)
  let showFramework = $state(false)
  let seq = 0

  let isJob = $derived(detail?.handlerName?.startsWith('job:') ?? false)
  let jobName = $derived(detail?.handlerName?.replace(/^job:/, '') ?? null)
  let headerEntries = $derived(Object.entries(detail?.headers ?? {}))
  let origin = $derived(
    detail?.originClass
      ? `${detail.originClass}#${detail.originMethod ?? '?'}${detail.lineNumber >= 0 ? `:${detail.lineNumber}` : ''}`
      : null
  )

  // Frames from the JDK and common libraries are dimmed, or collapsed when hidden
  const FRAMEWORK = /^\s+at (java|javax|jakarta|jdk|sun|com\.sun|org\.springframework|org\.apache|org\.hibernate|org\.aspectj|io\.netty)\./

  let lines = $derived.by(() => {
    const out: { text: string; kind: 'header' | 'cause' | 'app' | 'framework' | 'note' }[] = []
    let hidden = 0
    const flush = () => {
      if (hidden) out.push({ text: `    … ${hidden} framework frame${hidden === 1 ? '' : 's'} hidden`, kind: 'note' })
      hidden = 0
    }
    for (const text of (detail?.stacktrace ?? '').split('\n')) {
      if (FRAMEWORK.test(text)) {
        if (!showFramework) { hidden++; continue }
        out.push({ text, kind: 'framework' })
        continue
      }
      flush()
      out.push({ text, kind: /^\s+at /.test(text) ? 'app' : /^Caused by:/.test(text) ? 'cause' : 'header' })
    }
    flush()
    return out
  })

  async function loadDetails(id: string) {
    if (!id) {
      error = 'Missing exception ID'
      detail = null
      return
    }

    const mine = ++seq
    loading = true
    error = null
    try {
      const next = await getExceptionEvent(id)
      if (mine === seq) detail = next
    } catch (err) {
      if (mine === seq) {
        error = err instanceof Error ? err.message : 'Failed to load exception details'
        detail = null
      }
    } finally {
      if (mine === seq) loading = false
    }
  }

  async function copyStacktrace() {
    if (!detail?.stacktrace) return
    try {
      await navigator.clipboard.writeText(detail.stacktrace)
      copied = true
      setTimeout(() => (copied = false), 1500)
    } catch {
      copied = false
    }
  }

  $effect(() => {
    void loadDetails(resolvedId)
  })

  const lineCls = {
    header: 'text-text-strong',
    cause: 'text-danger',
    app: 'text-text-main',
    framework: 'text-text-faint',
    note: 'text-text-faint italic'
  } as const
</script>

<PageShell
  title="Exception"
  meta={detail ? `${detail.occurrenceCount} ${detail.occurrenceCount === 1 ? 'occurrence' : 'occurrences'}` : ''}
>
  <div class="flex items-center justify-between gap-3">
    <a href="#/exceptions" class="kp-link inline-flex items-center gap-1.5">
      <ArrowLeft class="h-4 w-4" />Exceptions
    </a>
    {#if detail}
      <button type="button" class="kp-btn" onclick={() => loadDetails(resolvedId)} disabled={loading}>
        <RefreshCw class="h-3.5 w-3.5 {loading ? 'animate-spin' : ''}" />Refresh
      </button>
    {/if}
  </div>

  {#if error && !detail}
    <div class="rounded-sm border border-danger/40 bg-danger/10 p-6">
      <h3 class="text-lg font-semibold text-danger">Couldn't load this exception</h3>
      <p class="mt-1 text-sm text-text-muted">{error}</p>
    </div>
  {:else if loading && !detail}
    <div class="flex flex-col items-center justify-center space-y-3 py-24">
      <div class="h-8 w-8 animate-spin rounded-full border-2 border-brand-primary/20 border-t-brand-primary"></div>
      <p class="font-mono text-xs text-text-faint">Loading exception…</p>
    </div>
  {:else if detail}
    <!-- Summary -->
    <section class="kp-card p-5 sm:p-6">
      <div class="flex flex-wrap items-center gap-2">
        <span class="kp-chip kp-chip-danger">{isJob ? 'JOB' : 'REQUEST'}</span>
        <span class="kp-chip kp-chip-neutral">{detail.occurrenceCount}× seen</span>
      </div>

      <h2 class="mt-3 break-all font-mono text-2xl font-semibold text-danger">{detail.simpleName}</h2>
      <p class="mt-1 break-all font-mono text-xs text-text-faint">{detail.exceptionType}</p>

      {#if detail.message}
        <p class="mt-4 break-words text-base text-text-strong">{detail.message}</p>
      {/if}

      <dl class="kp-dl mt-5 border-t border-border-subtle pt-4">
        <dt>First seen</dt>
        <dd>{detail.firstSeen ? new Date(detail.firstSeen).toLocaleString() : '—'}</dd>
        <dt>Last seen</dt>
        <dd>
          {detail.lastSeen ? new Date(detail.lastSeen).toLocaleString() : '—'}
          {#if detail.lastSeen}<span class="ml-1 text-text-faint">({ago(detail.lastSeen)})</span>{/if}
        </dd>
        <dt>Application</dt>
        <dd>{detail.applicationName ?? '—'}</dd>
      </dl>
    </section>

    <div class="grid grid-cols-1 gap-5 xl:grid-cols-2">
      <!-- Origin -->
      <section class="kp-card p-5">
        <h3 class="kp-eyebrow mb-4">Origin and root cause</h3>
        <dl class="kp-dl">
          <dt>Thrown at</dt>
          <dd class="font-mono text-xs">{origin ?? '—'}</dd>
          <dt>Root cause</dt>
          <dd class="font-mono text-xs">{detail.rootCauseType ?? '—'}</dd>
          <dt>Root message</dt>
          <dd>{detail.rootCauseMessage ?? '—'}</dd>
        </dl>
      </section>

      <!-- Context -->
      <section class="kp-card p-5">
        <h3 class="kp-eyebrow mb-4">{isJob ? 'Job context' : 'Request context'}</h3>
        <dl class="kp-dl">
          {#if isJob}
            <dt>Job</dt>
            <dd class="font-mono text-xs">{jobName ?? '—'}</dd>
          {:else}
            <dt>Request</dt>
            <dd class="font-mono text-xs">
              {#if detail.requestId}
                <a class="text-brand-text hover:underline" href={`#/requests/${enc(detail.requestId)}`}>
                  {detail.httpMethod ?? ''} {detail.requestUri ?? 'view request'}
                </a>
              {:else}
                {detail.httpMethod ?? ''} {detail.requestUri ?? '—'}
              {/if}
            </dd>
            <dt>Handler</dt>
            <dd class="font-mono text-xs">{detail.handlerName ?? '—'}</dd>
            <dt>Query string</dt>
            <dd class="font-mono text-xs">{detail.queryString ?? '—'}</dd>
            <dt>Client IP</dt>
            <dd class="font-mono text-xs">{detail.clientIp ?? '—'}</dd>
          {/if}
          <dt>Trace ID</dt>
          <dd class="font-mono text-xs">{detail.traceId ?? '—'}</dd>
          <dt>Span ID</dt>
          <dd class="font-mono text-xs">{detail.spanId ?? '—'}</dd>
          {#if detail.linkedQuerySpanId}
            <dt>Linked query</dt>
            <dd class="font-mono text-xs">{detail.linkedQuerySpanId}</dd>
          {/if}
        </dl>
      </section>
    </div>

    <!-- Stack trace -->
    <section class="kp-card p-5">
      <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
        <h3 class="kp-eyebrow">Stack trace</h3>
        {#if detail.stacktrace}
          <div class="flex items-center gap-4">
            <label class="flex cursor-pointer items-center gap-2 text-sm text-text-muted">
              <input type="checkbox" bind:checked={showFramework} class="accent-brand-primary" />
              Show framework frames
            </label>
            <button type="button" class="kp-btn" onclick={copyStacktrace}>
              {#if copied}<Check class="h-3.5 w-3.5" />Copied{:else}<Copy class="h-3.5 w-3.5" />Copy{/if}
            </button>
          </div>
        {/if}
      </div>

      {#if detail.stacktrace}
        <pre class="kp-code max-h-[560px]"><code>{#each lines as l}<span class="block whitespace-pre {lineCls[l.kind]}">{l.text}</span>{/each}</code></pre>
      {:else}
        <p class="text-sm text-text-faint">No stack trace recorded.</p>
      {/if}
    </section>

    <!-- Headers -->
    <section class="kp-card p-5">
      <h3 class="kp-eyebrow mb-4">Request headers ({headerEntries.length})</h3>
      {#if headerEntries.length === 0}
        <p class="text-sm text-text-faint">No headers captured{isJob ? ' (this exception came from a job)' : ''}.</p>
      {:else}
        <dl class="kp-dl">
          {#each headerEntries as [key, value] (key)}
            <dt class="font-mono normal-case">{key}</dt>
            <dd class="font-mono text-xs">{value}</dd>
          {/each}
        </dl>
      {/if}
    </section>
  {/if}
</PageShell>