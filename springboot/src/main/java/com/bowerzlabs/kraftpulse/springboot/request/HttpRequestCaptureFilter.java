//package com.bowerzlabs.kraftpulse.springboot.request;
//
//import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
//import com.bowerzlabs.kraftpulse.core.trace.OtelTraceProvider;
//import com.bowerzlabs.kraftpulse.core.trace.TraceContext;
//import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
//import com.bowerzlabs.kraftpulse.shared.context.RequestScope;
//import com.bowerzlabs.kraftpulse.shared.model.ApplicationInboundHttpRequestEvent;
//import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
//import jakarta.servlet.FilterChain;
//import jakarta.servlet.ServletException;
//import jakarta.servlet.http.HttpFilter;
//import jakarta.servlet.http.HttpServletRequest;
//import jakarta.servlet.http.HttpServletResponse;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//
//import java.io.IOException;
//import java.time.Instant;
//import java.util.UUID;
//
///** Module: springboot-starter */
//public class HttpRequestCaptureFilter extends HttpFilter {
//
//    private static final Logger log = LoggerFactory.getLogger(HttpRequestCaptureFilter.class);
//
//    public static final String TRACE_ID_ATTRIBUTE = "kraftpulse.traceId";
//    public static final String SPAN_ID_ATTRIBUTE = "kraftpulse.spanId";
//    public static final String INBOUND_REQUEST_ID = "kraftpulse.requestId";
//    /** Map<String, Integer>: normalized SQL -> number of executions in this request. */
//    public static final String N_PLUS_ONE_ATTRIBUTE = "kraftpulse.nPlusOne";
//
//    private final KraftPulseCaptureService captureService;
//    private final InboundHttpRequestEventBuilder eventBuilder;
//    private final TraceProvider traceProvider;
//    private final NPlusOneDetector nPlusOneDetector;
//    private final String cleanDashboardPath;
//
//    public HttpRequestCaptureFilter(
//            KraftPulseCaptureService captureService,
//            InboundHttpRequestEventBuilder eventBuilder,
//            TraceProvider traceProvider,
//            NPlusOneDetector nPlusOneDetector,
//            String dashboardPath,
//            String applicationName
//    ) {
//        this.captureService = captureService;
//        this.eventBuilder = eventBuilder;
//        this.traceProvider = traceProvider;
//        this.nPlusOneDetector = nPlusOneDetector;
//
//        String path = dashboardPath != null ? dashboardPath : "/kraft/pulse";
//        if (path.endsWith("/**")) path = path.substring(0, path.length() - 3);
//        else if (path.endsWith("/*")) path = path.substring(0, path.length() - 2);
//        this.cleanDashboardPath = path;
//    }
//
//    @Override
//    protected void doFilter(
//            HttpServletRequest request,
//            HttpServletResponse response,
//            FilterChain chain
//    ) throws IOException, ServletException {
//        String uri = request.getRequestURI();
//
//        if (shouldSkip(uri)) {
//            chain.doFilter(request, response);
//            return;
//        }
//
//        String requestId = UUID.randomUUID().toString();
//
//        // Bind the request id early into the trace provider context
//        if (traceProvider instanceof OtelTraceProvider otelProvider) {
//            otelProvider.setRequestIdentifier(requestId);
//        }
//
//        TraceIds traceIds = resolveTraceIds(requestId);
//
//        request.setAttribute(INBOUND_REQUEST_ID, requestId);
//        request.setAttribute(TRACE_ID_ATTRIBUTE, traceIds.traceId());
//        request.setAttribute(SPAN_ID_ATTRIBUTE, traceIds.spanId());
//
//        // Lets JDBC queries on this thread be attributed to this request.
//        RequestScope.set(requestId);
//
//        Instant startedAt = Instant.now();
//        long startNanos = System.nanoTime();
//        Throwable unhandledException = null;
//
//        try {
//            chain.doFilter(request, response);
//        } catch (IOException | ServletException | RuntimeException | Error ex) {
//            unhandledException = ex;
//            throw ex;
//        } finally {
//            NPlusOneDetector.RequestSummary summary = nPlusOneDetector != null
//                    ? nPlusOneDetector.finish(requestId)
//                    : NPlusOneDetector.RequestSummary.EMPTY;
//            RequestScope.clear();
//            if (summary.hasNPlusOne()) {
//                request.setAttribute(N_PLUS_ONE_ATTRIBUTE, summary.repeatedQueries());
//            }
//
//            if (captureService != null) {
//                try {
//                    long durationNanos = System.nanoTime() - startNanos;
//                    ApplicationInboundHttpRequestEvent event = eventBuilder.build(
//                            request, response, startedAt, durationNanos, unhandledException, summary
//                    );
//                    captureService.captureInboundRequest(event);
//                } catch (RuntimeException ex) {
//                    log.warn("Failed to capture inbound request telemetry for requestId={}", requestId, ex);
//                }
//            }
//        }
//    }
//
//    private boolean shouldSkip(String uri) {
//        if (uri == null) return true;
//        if (uri.startsWith(cleanDashboardPath) || uri.contains("/kraft/pulse/api") || uri.contains("/kraftpulse/api")) {
//            return true;
//        }
//        if (uri.equals("/favicon.ico") || uri.equals("/error")) {
//            return true;
//        }
//        String lower = uri.toLowerCase();
//        return lower.endsWith(".css") || lower.endsWith(".js") || lower.endsWith(".png") ||
//                lower.endsWith(".jpg") || lower.endsWith(".ico") || lower.endsWith(".svg") ||
//                lower.endsWith(".woff") || lower.endsWith(".woff2") || lower.endsWith(".map");
//    }
//
//    private TraceIds resolveTraceIds(String requestId) {
//        if (traceProvider != null) {
//            try {
//                TraceContext ctx = traceProvider.currentContext();
//                if (ctx != null && isValid(ctx.traceId(), 32, "0{32}") && isValid(ctx.spanId(), 16, "0{16}")) {
//                    return new TraceIds(requestId, ctx.traceId(), ctx.spanId());
//                }
//            } catch (RuntimeException ignored) {
//            }
//        }
//        return new TraceIds(
//                requestId,
//                UUID.randomUUID().toString().replace("-", ""),
//                UUID.randomUUID().toString().replace("-", "").substring(0, 16)
//        );
//    }
//
//    private boolean isValid(String val, int len, String zeros) {
//        return val != null && val.matches("[0-9a-fA-F]{" + len + "}") && !val.matches(zeros);
//    }
//
//    private record TraceIds(String requestId, String traceId, String spanId) {
//    }
//}

package com.bowerzlabs.kraftpulse.springboot.request;

import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
import com.bowerzlabs.kraftpulse.core.trace.OtelTraceProvider;
import com.bowerzlabs.kraftpulse.core.trace.TraceContext;
import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
import com.bowerzlabs.kraftpulse.shared.context.RequestScope;
import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
import com.bowerzlabs.kraftpulse.shared.model.ApplicationInboundHttpRequestEvent;
import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseModuleRegistry;
import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseModuleRegistry.Module;
import com.bowerzlabs.kraftpulse.springboot.resources.RequestResourceProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.method.HandlerMethod;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Captures inbound requests. With a {@link KraftPulseModuleRegistry}, the finished request is
 * routed to the module that owns the matched controller; otherwise to the single capture service.
 * Module: springboot-starter
 */
public class HttpRequestCaptureFilter extends HttpFilter {

    private static final Logger log = LoggerFactory.getLogger(HttpRequestCaptureFilter.class);

    public static final String TRACE_ID_ATTRIBUTE = "kraftpulse.traceId";
    public static final String SPAN_ID_ATTRIBUTE = "kraftpulse.spanId";
    public static final String INBOUND_REQUEST_ID = "kraftpulse.requestId";
    /** Map<String, Integer>: normalized SQL -> number of executions in this request. */
    public static final String N_PLUS_ONE_ATTRIBUTE = "kraftpulse.nPlusOne";
    /** RequestResourceProbe.Usage: allocation, CPU time, heap and GC for this request (absent when disabled). */
    public static final String RESOURCES_ATTRIBUTE = "kraftpulse.resources";

    /** Same value as HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, without a spring-webmvc dependency. */
    private static final String BEST_MATCHING_HANDLER_ATTRIBUTE =
            "org.springframework.web.servlet.HandlerMapping.bestMatchingHandler";

    private final KraftPulseCaptureService captureService;
    private final InboundHttpRequestEventBuilder eventBuilder;
    private final TraceProvider traceProvider;
    private final NPlusOneDetector nPlusOneDetector;
    private final String cleanDashboardPath;
    private final KraftPulseModuleRegistry registry; // nullable
    private final RequestResourceProbe resourceProbe; // nullable
    private final List<Module> allModules;           // fallback + modules; empty without a registry

    public HttpRequestCaptureFilter(
            KraftPulseCaptureService captureService,
            InboundHttpRequestEventBuilder eventBuilder,
            TraceProvider traceProvider,
            NPlusOneDetector nPlusOneDetector,
            String dashboardPath,
            String applicationName
    ) {
        this(captureService, eventBuilder, traceProvider, nPlusOneDetector,
                dashboardPath, applicationName, null);
    }

    public HttpRequestCaptureFilter(
            KraftPulseCaptureService captureService,
            InboundHttpRequestEventBuilder eventBuilder,
            TraceProvider traceProvider,
            NPlusOneDetector nPlusOneDetector,
            String dashboardPath,
            String applicationName,
            KraftPulseModuleRegistry registry
    ) {
        this(captureService, eventBuilder, traceProvider, nPlusOneDetector,
                dashboardPath, applicationName, registry, null);
    }

    public HttpRequestCaptureFilter(
            KraftPulseCaptureService captureService,
            InboundHttpRequestEventBuilder eventBuilder,
            TraceProvider traceProvider,
            NPlusOneDetector nPlusOneDetector,
            String dashboardPath,
            String applicationName,
            KraftPulseModuleRegistry registry,
            RequestResourceProbe resourceProbe
    ) {
        this.resourceProbe = resourceProbe;
        this.captureService = captureService;
        this.eventBuilder = eventBuilder;
        this.traceProvider = traceProvider;
        this.nPlusOneDetector = nPlusOneDetector;
        this.registry = registry;

        List<Module> modules = new ArrayList<>();
        if (registry != null) {
            modules.add(registry.fallback());
            modules.addAll(registry.all());
        }
        this.allModules = List.copyOf(modules);

        String path = dashboardPath != null ? dashboardPath : "/kraft/pulse";
        if (path.endsWith("/**")) path = path.substring(0, path.length() - 3);
        else if (path.endsWith("/*")) path = path.substring(0, path.length() - 2);
        this.cleanDashboardPath = path;
    }

    @Override
    protected void doFilter(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {
        String uri = request.getRequestURI();

        if (shouldSkip(uri)) {
            chain.doFilter(request, response);
            return;
        }

        String requestId = UUID.randomUUID().toString();

        // Bind the request id early into the trace provider context
        if (traceProvider instanceof OtelTraceProvider otelProvider) {
            otelProvider.setRequestIdentifier(requestId);
        }

        TraceIds traceIds = resolveTraceIds(requestId);

        request.setAttribute(INBOUND_REQUEST_ID, requestId);
        request.setAttribute(TRACE_ID_ATTRIBUTE, traceIds.traceId());
        request.setAttribute(SPAN_ID_ATTRIBUTE, traceIds.spanId());

        // Lets JDBC queries on this thread be attributed to this request.
        RequestScope.set(requestId);

        Instant startedAt = Instant.now();
        long startNanos = System.nanoTime();
        Throwable unhandledException = null;
        RequestResourceProbe.Start resourceStart = resourceProbe != null ? resourceProbe.begin() : null;

        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException | Error ex) {
            unhandledException = ex;
            throw ex;
        } finally {
            // First thing in finally, so the filter's own bookkeeping is not counted against the request.
            if (resourceProbe != null && resourceStart != null) {
                request.setAttribute(RESOURCES_ATTRIBUTE, resourceProbe.end(resourceStart));
            }
            // The handler is only known after the chain ran, so the owner is resolved here.
            Module owner = resolveOwner(request, unhandledException);

            NPlusOneDetector.RequestSummary summary = finishDetectors(requestId, owner);
            RequestScope.clear();
            if (summary.hasNPlusOne()) {
                request.setAttribute(N_PLUS_ONE_ATTRIBUTE, summary.repeatedQueries());
            }

            KraftPulseCaptureService target = owner != null ? owner.capture() : captureService;
            if (target != null) {
                try {
                    long durationNanos = System.nanoTime() - startNanos;
                    ApplicationInboundHttpRequestEvent event = eventBuilder.build(
                            request, response, startedAt, durationNanos, unhandledException, summary
                    );
                    target.captureInboundRequest(event);
                } catch (Exception ex) { // not just RuntimeException: Exposed throws a checked SQLException
                    log.warn("Failed to capture inbound request telemetry for requestId={}", requestId, ex);
                }
            }
        }
    }

    /**
     * Owner = module of the matched controller. Without a handler (404, static resources,
     * exceptions thrown before mapping) falls back to the first module frame of the exception,
     * then to the default instance. Returns null when no registry is configured.
     */
    private Module resolveOwner(HttpServletRequest request, Throwable unhandled) {
        if (registry == null) {
            return null;
        }
        try {
            Object handler = request.getAttribute(BEST_MATCHING_HANDLER_ATTRIBUTE);
            if (handler instanceof HandlerMethod hm) {
                return registry.resolve(hm.getBeanType());
            }
            if (unhandled != null) {
                for (StackTraceElement frame : unhandled.getStackTrace()) {
                    Module m = registry.resolve(frame.getClassName());
                    if (m != registry.fallback()) {
                        return m;
                    }
                }
            }
        } catch (RuntimeException ex) {
            log.debug("KraftPulse could not resolve the module for {}", request.getRequestURI(), ex);
        }
        return registry.fallback();
    }

    /**
     * Every module has its own detector, and a request can run queries owned by several modules.
     * Each detector must be finished so no per-request state leaks. The owner's summary is reported
     * if it found an N+1, otherwise the first other module that did.
     */
    private NPlusOneDetector.RequestSummary finishDetectors(String requestId, Module owner) {
        if (registry == null) {
            return nPlusOneDetector != null
                    ? nPlusOneDetector.finish(requestId)
                    : NPlusOneDetector.RequestSummary.EMPTY;
        }

        NPlusOneDetector.RequestSummary ownerSummary = null;
        NPlusOneDetector.RequestSummary firstWithNPlusOne = null;
        for (Module m : allModules) {
            if (m.detector() == null) {
                continue;
            }
            NPlusOneDetector.RequestSummary s = m.detector().finish(requestId);
            if (m == owner) {
                ownerSummary = s;
            }
            if (firstWithNPlusOne == null && s != null && s.hasNPlusOne()) {
                firstWithNPlusOne = s;
            }
        }
        if (ownerSummary != null && ownerSummary.hasNPlusOne()) {
            return ownerSummary;
        }
        if (firstWithNPlusOne != null) {
            return firstWithNPlusOne;
        }
        return ownerSummary != null ? ownerSummary : NPlusOneDetector.RequestSummary.EMPTY;
    }

    private boolean shouldSkip(String uri) {
        if (uri == null) return true;
        if (uri.startsWith(cleanDashboardPath) || uri.contains("/kraft/pulse/api") || uri.contains("/kraftpulse/api")) {
            return true;
        }
        if (uri.equals("/favicon.ico") || uri.equals("/error")) {
            return true;
        }
        String lower = uri.toLowerCase();
        return lower.endsWith(".css") || lower.endsWith(".js") || lower.endsWith(".png") ||
                lower.endsWith(".jpg") || lower.endsWith(".ico") || lower.endsWith(".svg") ||
                lower.endsWith(".woff") || lower.endsWith(".woff2") || lower.endsWith(".map");
    }

    private TraceIds resolveTraceIds(String requestId) {
        if (traceProvider != null) {
            try {
                TraceContext ctx = traceProvider.currentContext();
                if (ctx != null && isValid(ctx.traceId(), 32, "0{32}") && isValid(ctx.spanId(), 16, "0{16}")) {
                    return new TraceIds(requestId, ctx.traceId(), ctx.spanId());
                }
            } catch (RuntimeException ignored) {
            }
        }
        return new TraceIds(
                requestId,
                UUID.randomUUID().toString().replace("-", ""),
                UUID.randomUUID().toString().replace("-", "").substring(0, 16)
        );
    }

    private boolean isValid(String val, int len, String zeros) {
        return val != null && val.matches("[0-9a-fA-F]{" + len + "}") && !val.matches(zeros);
    }

    private record TraceIds(String requestId, String traceId, String spanId) {
    }
}