package com.bowerzlabs.kraftpulse.core.capture;

import com.bowerzlabs.kraftpulse.core.enrichment.EnrichmentPipeline;
import com.bowerzlabs.kraftpulse.shared.model.*;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Entry point for capturing events. Observability must never break the host application, so
 * every capture method swallows and logs failures. This includes checked exceptions such as
 * Exposed's SQLException-based errors, which Java callers cannot see in a method signature.
 */
public class KraftPulseCaptureService implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(KraftPulseCaptureService.class.getName());
    private static final long LOG_EVERY_MS = 30_000;

    private final KraftPulseEventStore store;
    private final EnrichmentPipeline pipeline;
    private final AtomicLong lastLoggedAt = new AtomicLong(0);

    public KraftPulseCaptureService(KraftPulseEventStore store, EnrichmentPipeline pipeline) {
        this.store = Objects.requireNonNull(store, "store must not be null");
        this.pipeline = Objects.requireNonNull(pipeline, "pipeline must not be null");
    }

    public void captureQueryEvent(ApplicationQueryEvent event) {
        safely("query", () -> pipeline.onQueryCompleted(event));
    }

    public void captureInboundRequest(ApplicationInboundHttpRequestEvent event) {
        safely("inbound request", () -> pipeline.onRequestCompleted(event));
    }

    public void captureException(ApplicationExceptionEvent event) {
        safely("exception", () -> pipeline.onExceptionCaptured(event));
    }

    public void captureOutboundCall(ApplicationOutboundHttpRequestEvent event) {
        safely("outbound call", () -> pipeline.onOutboundCallCompleted(event));
    }

    public void captureScheduledJob(ApplicationJobScheduledJobEvent event) {
        safely("scheduled job", () -> pipeline.onScheduledJobCompleted(event));
    }

    /** The store this service writes to; the dashboard reads module data through it. */
    public KraftPulseEventStore store() {
        return store;
    }

    private void safely(String what, Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            report(what, e);
        }
    }

    /** One line per 30 seconds at most, so a broken store cannot flood the log. */
    private void report(String what, Exception e) {
        LOG.log(System.Logger.Level.DEBUG, "KraftPulse capture failed for " + what, e);
        long now = System.currentTimeMillis();
        long last = lastLoggedAt.get();
        if (now - last >= LOG_EVERY_MS && lastLoggedAt.compareAndSet(last, now)) {
            LOG.log(System.Logger.Level.WARNING,
                    "KraftPulse could not record a " + what + " (further failures suppressed for 30s): " + e);
        }
    }

    @Override
    public void close() {
        store.close();
    }
}