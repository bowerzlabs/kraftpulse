package com.bowerzlabs.kraftpulse.springboot.telemetry;

import com.bowerzlabs.kraftpulse.core.trace.TraceContext;
import com.bowerzlabs.kraftpulse.core.trace.TraceResolver;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.context.Scope;

import java.util.function.Function;

public final class KraftPulseTelemetry {

    private final TraceResolver traceResolver;

    public KraftPulseTelemetry(TraceResolver traceResolver) {
        this.traceResolver = traceResolver;
    }

    /**
     * Creates a new scoped span for an operation, activates it in thread context,
     * passes the current {@link TraceContext} to the execution block, and ensures the span is closed.
     */
    public <T> T withRequestSpan(String name, Function<TraceContext, T> block) {
        Span span = traceResolver.tracer().spanBuilder(name).startSpan();
        try (Scope ignored = span.makeCurrent()) {
            SpanContext spanContext = span.getSpanContext();
            TraceContext context = new TraceContext(
                    spanContext.getTraceId(),
                    spanContext.getSpanId(),
                    spanContext.isSampled()
            );
            return block.apply(context);
        } finally {
            span.end();
        }
    }

    /**
     * Resolves the active {@link TraceContext} from thread-local execution context.
     */
    public TraceContext currentContext() {
        SpanContext spanContext = Span.current().getSpanContext();
        if (spanContext.isValid()) {
            return new TraceContext(
                    spanContext.getTraceId(),
                    spanContext.getSpanId(),
                    spanContext.isSampled()
            );
        }
        return new TraceContext(null, null, false);
    }

    /**
     * Exposes the underlying {@link TraceResolver}.
     */
    public TraceResolver getTraceResolver() {
        return traceResolver;
    }
}