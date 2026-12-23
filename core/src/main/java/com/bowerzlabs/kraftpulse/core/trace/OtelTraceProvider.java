package com.bowerzlabs.kraftpulse.core.trace;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.context.Scope;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class OtelTraceProvider implements TraceProvider {

    private final TraceResolver resolver;
    private static final ThreadLocal<String> CURRENT_REQUEST_ID = new ThreadLocal<>();

    private final ConcurrentMap<TraceContext, ActiveSpan> activeSpans =
            new ConcurrentHashMap<>();

    public OtelTraceProvider(OpenTelemetry openTelemetry) {
        this.resolver = new TraceResolver(
                Objects.requireNonNull(openTelemetry, "openTelemetry")
        );
    }

    public TraceResolver getResolver() {
        return resolver;
    }

    public void setRequestIdentifier(String requestId) {
        if (requestId != null) {
            CURRENT_REQUEST_ID.set(requestId);
        } else {
            CURRENT_REQUEST_ID.remove();
        }
    }

    @Override
    public TraceContext currentContext() {
        SpanContext context = Span.current().getSpanContext();
        String requestId = CURRENT_REQUEST_ID.get();

        if (!context.isValid()) {
            return new TraceContext(requestId, null, null, false);
        }

        return new TraceContext(
                requestId,
                context.getTraceId(),
                context.getSpanId(),
                context.isSampled()
        );
    }


    @Override
    public TraceContext startTrace(String operationName) {
        Span span = resolver.tracer()
                .spanBuilder(operationName)
                .setNoParent()
                .setSpanKind(SpanKind.INTERNAL)
                .startSpan();

        return activate(span);
    }

    @Override
    public TraceContext startChildSpan(String operationName) {
        Span span = resolver.tracer()
                .spanBuilder(operationName)
                .setSpanKind(SpanKind.INTERNAL)
                .startSpan();

        return activate(span);
    }

    private TraceContext activate(Span span) {
        Scope scope = span.makeCurrent();
        SpanContext spanContext = span.getSpanContext();
        String requestId = CURRENT_REQUEST_ID.get();

        TraceContext traceContext = new TraceContext(
                requestId,
                spanContext.getTraceId(),
                spanContext.getSpanId(),
                spanContext.isSampled()
        );

        activeSpans.put(traceContext, new ActiveSpan(span, scope));

        return traceContext;
    }

    @Override
    public void endTrace(TraceContext context) {
        end(context);
    }

    @Override
    public void endSpan(TraceContext context) {
        end(context);
    }

    private void end(TraceContext context) {
        if (context == null) {
            return;
        }

        ActiveSpan active = activeSpans.remove(context);

        if (active != null) {
            try {
                active.scope().close();
            } finally {
                active.span().end();
                CURRENT_REQUEST_ID.remove();
            }
        }
    }

    private record ActiveSpan(Span span, Scope scope) {
    }


}