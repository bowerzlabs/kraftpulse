package com.bowerzlabs.kraftpulse.springboot.module;

import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/**
 * A {@link KraftPulseEventStore} that forwards every call to the store of the module selected for
 * the current request. Dashboard controllers keep injecting a plain KraftPulseEventStore and need
 * no changes. {@code close()} is a no-op: store lifecycles belong to the module registry.
 */
public final class KraftPulseRoutingEventStore {

    private KraftPulseRoutingEventStore() {
    }

    public static KraftPulseEventStore create(KraftPulseStoreSelector selector) {
        if (!KraftPulseEventStore.class.isInterface()) {
            throw new IllegalStateException("KraftPulseEventStore is not an interface, so it cannot be proxied. "
                    + "Extract an interface, or inject KraftPulseStoreSelector into the dashboard controllers "
                    + "and call selector.current() instead.");
        }

        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> "KraftPulseRoutingEventStore";
                };
            }
            if ("close".equals(method.getName()) && method.getParameterCount() == 0) {
                return null;
            }
            try {
                return method.invoke(selector.current(), args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        };

        return (KraftPulseEventStore) Proxy.newProxyInstance(
                KraftPulseEventStore.class.getClassLoader(),
                new Class<?>[]{KraftPulseEventStore.class},
                handler);
    }
}