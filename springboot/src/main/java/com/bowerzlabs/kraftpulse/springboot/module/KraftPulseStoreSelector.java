package com.bowerzlabs.kraftpulse.springboot.module;

import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseModuleRegistry.Module;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

/**
 * Decides which module's store the dashboard reads for the current request.
 *
 * <ol>
 *   <li>{@code ?module=<name>} on the request (unknown name: 404)</li>
 *   <li>the {@code kraftpulse.module} cookie set by {@code /kraft/pulse/switch} (unknown name: ignored)</li>
 *   <li>the default instance (also used outside a web request)</li>
 * </ol>
 */
public final class KraftPulseStoreSelector {

    public static final String PARAM = "module";
    public static final String COOKIE = "kraftpulse.module";

    public record ModuleInfo(String name, String basePackage) {
    }

    private final KraftPulseModuleRegistry registry;

    public KraftPulseStoreSelector(KraftPulseModuleRegistry registry) {
        this.registry = registry;
    }

    public KraftPulseEventStore current() {
        Module m = currentModule();
        if (m.capture() == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "KraftPulse module '" + m.name() + "' has no active store");
        }
        return m.capture().store();
    }

    public Module currentModule() {
        HttpServletRequest request = request();
        if (request != null) {
            String param = request.getParameter(PARAM);
            if (param != null && !param.isBlank()) {
                Module m = registry.byName(param);
                if (m == null) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown KraftPulse module: " + param);
                }
                return m;
            }
            String fromCookie = cookie(request);
            if (fromCookie != null) {
                Module m = registry.byName(fromCookie);
                if (m != null) {
                    return m;
                }
            }
        }
        return registry.fallback();
    }

    public boolean exists(String name) {
        return registry.byName(name) != null;
    }

    /** The default instance first, then every active module. */
    public List<ModuleInfo> modules() {
        List<ModuleInfo> out = new ArrayList<>();
        out.add(new ModuleInfo(registry.fallback().name(), registry.fallback().basePackage()));
        registry.all().forEach(m -> out.add(new ModuleInfo(m.name(), m.basePackage())));
        return out;
    }

    private static HttpServletRequest request() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                ? attrs.getRequest() : null;
    }

    private static String cookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (COOKIE.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}