package com.bowerzlabs.kraftpulse.springboot.outbound;

/** Identity of the incoming request a call belongs to. Any component may be null. */
public record CallContext(String requestId, String traceId, String spanId) {
}