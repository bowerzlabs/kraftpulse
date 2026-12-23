package com.bowerzlabs.kraftpulse.springboot.module;

import com.bowerzlabs.kraftpulse.core.KraftPulseEntry;
import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
import com.bowerzlabs.kraftpulse.shared.config.KraftPulseSettings;
import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.util.ClassUtils;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Maps application classes to the module that owns them (longest base-package prefix wins).
 * Anything that matches no module is handled by the fallback (the default instance).
 */
public final class KraftPulseModuleRegistry implements DisposableBean {

    /** A module's runtime state. {@code detector} is per module because thresholds can differ. */
    public record Module(String name,
                         String basePackage,
                         KraftPulseCaptureService capture,
                         KraftPulseSettings settings,
                         NPlusOneDetector detector) {
    }

    private static final StackWalker WALKER = StackWalker.getInstance();

    private final Module fallback;
    private final List<Module> modules; // longest package first
    private final ConcurrentMap<String, Module> cache = new ConcurrentHashMap<>();

    public KraftPulseModuleRegistry(Module fallback, Collection<Module> modules) {
        this.fallback = fallback;
        this.modules = modules.stream()
                .sorted(Comparator.comparingInt((Module m) -> m.basePackage().length()).reversed())
                .toList();
    }

    /** Resolve by class; CGLIB/proxy classes are unwrapped to the user class first. */
    public Module resolve(Class<?> type) {
        return resolve(ClassUtils.getUserClass(type).getName());
    }

    public Module resolve(String className) {
        return cache.computeIfAbsent(className, this::match);
    }

    /**
     * For code with no natural owner (e.g. JDBC queries): the explicit {@link KraftPulseModuleContext}
     * if one is set on this thread, otherwise the first stack frame that belongs to a module.
     */
    public Module resolveFromStack() {
        Module current = KraftPulseModuleContext.current();
        if (current != null) {
            return current;
        }
        return WALKER.walk(frames -> frames
                .map(StackWalker.StackFrame::getClassName)
                .filter(c -> !c.startsWith("com.bowerzlabs.kraftpulse")
                        && !c.startsWith("java.")
                        && !c.startsWith("jdk.")
                        && !c.startsWith("org.springframework."))
                .map(this::matchOrNull)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(fallback));
    }

    public Collection<Module> all() {
        return modules;
    }

    public Module fallback() {
        return fallback;
    }

    public Module byName(String name) {
        if (fallback.name().equals(name)) {
            return fallback;
        }
        return modules.stream().filter(m -> m.name().equals(name)).findFirst().orElse(null);
    }

    private Module match(String className) {
        Module m = matchOrNull(className);
        return m != null ? m : fallback;
    }

    private Module matchOrNull(String className) {
        for (Module m : modules) {
            if (className.startsWith(m.basePackage() + ".")) {
                return m;
            }
        }
        return null;
    }

    @Override
    public void destroy() {
        modules.forEach(m -> KraftPulseEntry.stop(instanceId(m.name())));
        KraftPulseEntry.stop(KraftPulseEntry.DEFAULT_INSTANCE);
    }

    public static String instanceId(String moduleName) {
        return "module:" + moduleName;
    }
}