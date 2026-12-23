package com.bowerzlabs.kraftpulse.springboot.module;

import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseModuleRegistry.Module;

/**
 * Thread-local "current module". Set it in aspects and filters once the owner is known, so code
 * running later on the same thread (JDBC listeners, outbound calls) routes to the same module.
 *
 * <pre>
 * try (var scope = KraftPulseModuleContext.enter(module)) {
 *     // work
 * }
 * </pre>
 */
public final class KraftPulseModuleContext {

    private static final ThreadLocal<Module> CURRENT = new ThreadLocal<>();

    private KraftPulseModuleContext() {
    }

    public static Scope enter(Module module) {
        Module previous = CURRENT.get();
        CURRENT.set(module);
        return () -> {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        };
    }

    public static Module current() {
        return CURRENT.get();
    }

    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}