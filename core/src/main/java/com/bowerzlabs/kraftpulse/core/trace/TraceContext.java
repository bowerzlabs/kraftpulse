package com.bowerzlabs.kraftpulse.core.trace;

public record TraceContext(
        String requestId,
        String traceId,
        String spanId,
        boolean sampled
) {
    public TraceContext(String traceId, String spanId, boolean sampled) {
        this(null, traceId, spanId, sampled);
    }
}