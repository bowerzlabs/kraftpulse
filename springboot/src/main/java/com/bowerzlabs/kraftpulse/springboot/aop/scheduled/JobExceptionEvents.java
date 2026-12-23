package com.bowerzlabs.kraftpulse.springboot.aop.scheduled;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationExceptionEvent;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;

/** Builds the exception record for a job that threw. Job exceptions have no HTTP context. */
final class JobExceptionEvents {

    private static final String[] FRAMEWORK_PREFIXES = {
            "java.", "javax.", "jakarta.", "jdk.", "sun.", "org.springframework.", "org.aspectj.", "com.bowerzlabs.kraftpulse.core.", "com.bowerzlabs.kraftpulse.shared.", "com.bowerzlabs.kraftpulse.springboot."
    };
    private static final int MAX_MESSAGE = 2_000;
    private static final int MAX_STACKTRACE = 20_000;

    private JobExceptionEvents() {}

    static ApplicationExceptionEvent from(Throwable ex, String requestId, String traceId, String spanId,
                                          String applicationName, String jobName) {
        Throwable root = rootCause(ex);
        StackTraceElement origin = originFrame(root);

        String originClass = origin != null ? origin.getClassName() : "unknown";
        String originMethod = origin != null ? origin.getMethodName() : "unknown";
        int line = origin != null ? origin.getLineNumber() : -1;

        return ApplicationExceptionEvent.createNew(
                fingerprint(ex.getClass().getName(), originClass, originMethod, line),
                requestId, traceId, spanId, applicationName,
                ex.getClass().getName(), ex.getClass().getSimpleName(), truncate(ex.getMessage(), MAX_MESSAGE),
                root.getClass().getName(), truncate(root.getMessage(), MAX_MESSAGE),
                originClass, originMethod, line,
                truncate(stackTrace(ex), MAX_STACKTRACE),
                null, null, null,        // httpMethod, requestUri, queryString: not an HTTP request
                "job:" + jobName,        // handlerName doubles as the job marker the UI can key on
                null,                    // clientIp
                Map.of()
        );
    }

    private static Throwable rootCause(Throwable ex) {
        Throwable current = ex;
        for (int depth = 0; depth < 20 && current.getCause() != null && current.getCause() != current; depth++) {
            current = current.getCause();
        }
        return current;
    }

    /** First frame in application code, falling back to the top frame. */
    private static StackTraceElement originFrame(Throwable t) {
        StackTraceElement[] frames = t.getStackTrace();
        for (StackTraceElement frame : frames) {
            if (!isFramework(frame.getClassName())) return frame;
        }
        return frames.length > 0 ? frames[0] : null;
    }

    private static boolean isFramework(String className) {
        for (String prefix : FRAMEWORK_PREFIXES) {
            if (className.startsWith(prefix)) return true;
        }
        return false;
    }

    private static String fingerprint(String type, String cls, String method, int line) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest((type + '|' + cls + '|' + method + '|' + line).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // SHA-256 is always available
        }
    }

    private static String stackTrace(Throwable ex) {
        StringWriter out = new StringWriter();
        ex.printStackTrace(new PrintWriter(out));
        return out.toString();
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}