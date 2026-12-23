package com.bowerzlabs.kraftpulse.sniffer.jdbc;

/**
 * Fallback used when no repository call is active on the thread (the classic lazy-loading N+1).
 * Finds the first application frame in the stack, e.g. "com.app.AuthorService" / "toDto:42".
 * Module: sql-sniffer
 */
public final class RepositoryMethodResolver {

    private static final String[] SKIP_PREFIXES = {
            "java.", "javax.", "jakarta.", "jdk.", "sun.", "com.sun.",
            "org.hibernate.", "org.springframework.", "org.aspectj.", "org.apache.",
            "com.zaxxer.", "net.ttddyy.", "org.sqlite.", "org.postgresql.", "com.mysql.", "org.h2.",
            "com.bowerzlabs.kraftpulse.sniffer.", "com.bowerzlabs.kraftpulse.core.",
            "com.bowerzlabs.kraftpulse.shared.", "com.bowerzlabs.kraftpulse.springboot.",
            "com.bowerzlabs.kraftpulse.sqlite."
    };

    private RepositoryMethodResolver() {
    }

    public static QueryRepositoryInfo resolveCaller() {
        for (StackTraceElement element : new Throwable().getStackTrace()) {
            String className = element.getClassName();
            if (className.contains("$$") || className.contains("$Proxy")) {
                continue;
            }
            if (isFramework(className)) {
                continue;
            }
            return new QueryRepositoryInfo(className, element.getMethodName() + ":" + element.getLineNumber());
        }
        return new QueryRepositoryInfo(null, null);
    }

    private static boolean isFramework(String className) {
        for (String prefix : SKIP_PREFIXES) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}