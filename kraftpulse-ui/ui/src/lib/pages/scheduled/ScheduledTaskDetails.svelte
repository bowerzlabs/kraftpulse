<script lang="ts">
    import { onDestroy } from 'svelte'
    import { getScheduledJobDetails, type ScheduledJobDetail } from '../../api/kraftpulse'

    /** Filled in by svelte-spa-router for the route /scheduled/:id */
    export let params: { id?: string } = {}

    /** Where "Back to jobs" goes. Change it to wherever your jobs list lives. */
    const BACK_HREF = '#/lifecycle'

    let job: ScheduledJobDetail | null = null
    let loading = true
    let error: string | null = null
    let requestedId: string | undefined
    let copiedKey: string | null = null
    let copyTimer: ReturnType<typeof setTimeout> | undefined

    // Reload when the route changes to a different run, without needing the page to be recreated.
    $: if (params?.id && params.id !== requestedId) {
        requestedId = params.id
        load(params.id)
    }

    $: finishedAt = job ? new Date(new Date(job.timestamp).getTime() + job.durationMs).toISOString() : null

    async function load(id: string) {
        loading = true
        error = null
        job = null
        try {
            const result = await getScheduledJobDetails(id)
            if (id === requestedId) job = result // ignore a slow answer for a run we have already left
        } catch (e) {
            if (id === requestedId) error = e instanceof Error ? e.message : 'Failed to load this job run'
        } finally {
            if (id === requestedId) loading = false
        }
    }

    async function copy(key: string, value: string) {
        try {
            await navigator.clipboard.writeText(value)
            copiedKey = key
            clearTimeout(copyTimer)
            copyTimer = setTimeout(() => (copiedKey = null), 1500)
        } catch {
            // The clipboard is unavailable outside secure contexts, so there is nothing useful to show.
        }
    }

    onDestroy(() => clearTimeout(copyTimer))

    function formatDuration(ms: number | null | undefined): string {
        if (ms == null) return '-'
        if (ms < 1) return `${ms.toFixed(2)} ms`
        if (ms < 1000) return `${Math.round(ms)} ms`
        if (ms < 60_000) return `${(ms / 1000).toFixed(2)} s`
        const minutes = Math.floor(ms / 60_000)
        const seconds = Math.round((ms % 60_000) / 1000)
        return `${minutes} min ${seconds} s`
    }

    function formatDateTime(value: string | null): string {
        return value ? new Date(value).toLocaleString() : '-'
    }

    function ago(value: string): string {
        const seconds = Math.max(0, Math.round((Date.now() - new Date(value).getTime()) / 1000))
        if (seconds < 60) return 'just now'
        const minutes = Math.floor(seconds / 60)
        if (minutes < 60) return `${minutes} min ago`
        const hours = Math.floor(minutes / 60)
        if (hours < 24) return `${hours} h ago`
        const days = Math.floor(hours / 24)
        return `${days} day${days === 1 ? '' : 's'} ago`
    }

    function statusChipClass(status: string, failed: boolean): string {
        if (failed || status.toLowerCase() === 'failed') return 'kp-chip kp-chip-danger'
        if (status.toLowerCase() === 'success') return 'kp-chip kp-chip-success'
        return 'kp-chip kp-chip-neutral'
    }

    function statusLabel(status: string, failed: boolean): string {
        if (failed || status.toLowerCase() === 'failed') return 'FAILED'
        if (status.toLowerCase() === 'success') return 'SUCCESS'
        return status.toUpperCase()
    }

    const EXECUTION_LABELS: Record<string, string> = {
        scheduled: 'Scheduled',
        async: 'Async',
        runner: 'Runner',
        tracked: 'Tracked'
    }

    function executionLabel(type: string): string {
        return EXECUTION_LABELS[type.toLowerCase()] ?? type
    }
</script>

<svelte:head>
    <title>{job ? job.jobName : 'Job run'} - KraftPulse</title>
</svelte:head>

<div class="mx-auto w-full min-w-0 max-w-[1200px] space-y-6 p-4 sm:p-6 md:p-8">
    <a href={BACK_HREF} class="kp-link inline-block">Back to jobs</a>

    {#if loading}
        <div class="flex flex-col items-center justify-center gap-3 py-24" role="status">
            <div class="h-8 w-8 animate-spin rounded-full border-2 border-border-strong border-t-brand-primary"></div>
            <p class="font-mono text-xs text-text-faint">Loading job run...</p>
        </div>

    {:else if error}
        <div class="kp-card border-danger/40 p-5 sm:p-6" role="alert">
            <h1 class="text-base font-semibold text-danger">Could not load this job run</h1>
            <p class="mt-1 text-sm text-text-muted">{error}</p>
            <a href={BACK_HREF} class="kp-btn mt-4">Back to jobs</a>
        </div>

    {:else if job}

        <!-- Header: what ran, how it ended, how long it took -->
        <header class="kp-card flex flex-col gap-4 p-4 sm:flex-row sm:items-start sm:justify-between sm:p-6">
            <div class="min-w-0 space-y-3">
                <div class="flex flex-wrap items-center gap-2">
                    <span class={statusChipClass(job.status, job.error)}>{statusLabel(job.status, job.error)}</span>
                    <span class="kp-chip kp-chip-info">{executionLabel(job.executionType)}</span>
                </div>
                <h1 class="break-all font-mono text-lg font-semibold text-text-strong sm:text-xl">{job.jobName}</h1>
                {#if job.jobGroup}
                    <p class="text-sm text-text-muted">Group: {job.jobGroup}</p>
                {/if}
            </div>
            <div class="shrink-0 border-t border-border-subtle pt-3 sm:border-t-0 sm:pt-0 sm:text-right">
                <p class="font-mono text-3xl font-semibold text-brand-text">{formatDuration(job.durationMs)}</p>
                <p class="kp-eyebrow mt-1">Duration</p>
            </div>
        </header>

        <!-- Failure -->
        {#if job.error}
            <section class="kp-card space-y-3 border-danger/40 p-4 sm:p-6" aria-labelledby="failure-heading">
                <h2 id="failure-heading" class="kp-eyebrow !text-danger">What went wrong</h2>
                <p class="break-all font-mono text-sm font-semibold text-danger">{job.errorType ?? 'Unknown error'}</p>
                {#if job.errorMessage}
                    <pre class="kp-code whitespace-pre-wrap break-words text-text-main">{job.errorMessage}</pre>
                {:else}
                    <p class="text-sm text-text-muted">No error message was recorded.</p>
                {/if}
                <p class="text-sm text-text-muted">
                    {#if job.lastSuccessfulRun}
                        This job last succeeded {ago(job.lastSuccessfulRun)}, on {formatDateTime(job.lastSuccessfulRun)}.
                    {:else}
                        No successful run has been recorded for this job.
                    {/if}
                    Only the error type and message are stored for job runs, not a stack trace.
                </p>
            </section>
        {/if}

        <div class="grid gap-6 lg:grid-cols-2">

            <!-- Schedule and execution -->
            <section class="kp-card p-4 sm:p-6" aria-labelledby="schedule-heading">
                <h2 id="schedule-heading" class="mb-4 text-sm font-semibold text-text-strong">Schedule and execution</h2>
                <dl class="kp-dl">
                    <dt>Job</dt>
                    <dd class="break-all font-mono text-xs">{job.jobName}</dd>

                    <dt>Group</dt>
                    <dd>{job.jobGroup ?? '-'}</dd>

                    <dt>Type</dt>
                    <dd>{executionLabel(job.executionType)}</dd>

                    <dt>Schedule</dt>
                    <dd>
                        {#if job.cronExpression}
                            <code class="rounded-sm border border-border-subtle bg-bg-inset px-1.5 py-0.5 font-mono text-xs">{job.cronExpression}</code>
                        {:else}
                            <span class="text-text-muted">Not cron based</span>
                        {/if}
                    </dd>

                    <dt>Thread</dt>
                    <dd class="break-all font-mono text-xs">{job.threadName ?? '-'}</dd>

                    <dt>Application</dt>
                    <dd>{job.applicationName}</dd>
                </dl>
            </section>

            <!-- Timing -->
            <section class="kp-card p-4 sm:p-6" aria-labelledby="timing-heading">
                <h2 id="timing-heading" class="mb-4 text-sm font-semibold text-text-strong">Timing</h2>
                <dl class="kp-dl">
                    <dt>Ran at</dt>
                    <dd>{formatDateTime(job.timestamp)}</dd>

                    <dt>Finished</dt>
                    <dd>{formatDateTime(finishedAt)}</dd>

                    <dt>Duration</dt>
                    <dd class="font-mono text-xs">{formatDuration(job.durationMs)}</dd>

                    <dt>Last success</dt>
                    <dd>
                        {#if job.lastSuccessfulRun}
                            {formatDateTime(job.lastSuccessfulRun)}
                            <span class="text-text-muted">({ago(job.lastSuccessfulRun)})</span>
                        {:else}
                            <span class="text-text-muted">None recorded</span>
                        {/if}
                    </dd>
                </dl>
            </section>
        </div>

        <!-- Identifiers -->
        <section class="kp-card p-4 sm:p-6" aria-labelledby="ids-heading">
            <h2 id="ids-heading" class="mb-4 text-sm font-semibold text-text-strong">Identifiers</h2>
            <div class="space-y-2">
                {#each [
                    { key: 'trace', label: 'Trace id', value: job.traceId },
                    { key: 'span', label: 'Span id', value: job.spanId },
                    { key: 'run', label: 'Run id', value: job.id }
                ] as item (item.key)}
                    <div class="kp-row flex flex-wrap items-center justify-between gap-3 p-3">
                        <div class="min-w-0">
                            <p class="kp-eyebrow">{item.label}</p>
                            <p class="mt-1 break-all font-mono text-xs text-text-main">{item.value}</p>
                        </div>
                        <button
                            type="button"
                            class="kp-btn"
                            on:click={() => copy(item.key, item.value)}
                            aria-label={`Copy ${item.label.toLowerCase()}`}
                        >
                            {copiedKey === item.key ? 'Copied' : 'Copy'}
                        </button>
                    </div>
                {/each}
            </div>
        </section>

    {/if}
</div>