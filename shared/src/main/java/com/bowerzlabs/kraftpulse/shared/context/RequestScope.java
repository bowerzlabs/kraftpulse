package com.bowerzlabs.kraftpulse.shared.context;

/**
 * Holds the id of the HTTP request being handled by the current thread, so that
 * JDBC queries executed on that thread can be attributed to it.
 * Module: shared
 */
public final class RequestScope {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private RequestScope() {
    }

    public static void set(String requestId) {
        CURRENT.set(requestId);
    }

    /** @return the current request id, or null when not inside a tracked request. */
    public static String current() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}