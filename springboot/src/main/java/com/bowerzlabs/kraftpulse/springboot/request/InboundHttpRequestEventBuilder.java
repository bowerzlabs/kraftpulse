package com.bowerzlabs.kraftpulse.springboot.request;

import com.bowerzlabs.kraftpulse.core.trace.TraceContext;
import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
import com.bowerzlabs.kraftpulse.shared.constants.HttpMethod;
import com.bowerzlabs.kraftpulse.shared.model.ApplicationInboundHttpRequestEvent;
import com.bowerzlabs.kraftpulse.shared.model.EventMetadata;
import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Module: springboot-starter */
public class InboundHttpRequestEventBuilder {

    private static final String[] SENSITIVE_HEADER_PARTS = {
            "authorization", "cookie", "api-key", "apikey", "token", "secret", "x-auth", "password"
    };
    private static final String[] SENSITIVE_PARAM_PARTS = {
            "password", "passwd", "secret", "token", "key", "auth", "credential", "session", "jwt", "signature"
    };

    private final String applicationName;
    private final TraceProvider traceProvider;

    public InboundHttpRequestEventBuilder(String applicationName, TraceProvider traceProvider) {
        this.applicationName = applicationName != null ? applicationName : "kraftpulse-app";
        this.traceProvider = traceProvider;
    }

    public ApplicationInboundHttpRequestEvent build(
            HttpServletRequest request,
            HttpServletResponse response,
            Instant startedAt,
            long durationNanos,
            Throwable unhandledException,
            NPlusOneDetector.RequestSummary queries
    ) {
        String requestId = (String) request.getAttribute(HttpRequestCaptureFilter.INBOUND_REQUEST_ID);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
            request.setAttribute(HttpRequestCaptureFilter.INBOUND_REQUEST_ID, requestId);
        }

        TraceIds ids = resolveTraceIds(request);
        EventMetadata metadata = new EventMetadata(requestId, Instant.now(), applicationName, ids.traceId(), ids.spanId());

        String matchingPattern = (String) request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (matchingPattern == null) matchingPattern = request.getRequestURI();

        String controllerClass = null;
        String handlerMethodName = null;
        Object handler = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);
        if (handler instanceof HandlerMethod hm) {
            controllerClass = hm.getBeanType().getSimpleName();
            handlerMethodName = hm.getMethod().getName();
        } else if (handler != null) {
            controllerClass = handler.getClass().getSimpleName();
        }

        int statusCode = response.getStatus();
        if (unhandledException != null && statusCode < 400) {
            statusCode = 500;
        }

        NPlusOneDetector.RequestSummary q = queries != null ? queries : NPlusOneDetector.RequestSummary.EMPTY;

        return ApplicationInboundHttpRequestEvent.create(
                metadata,
                HttpMethod.valueOf(request.getMethod().toUpperCase(Locale.ROOT)),
                request.getRequestURI(),
                matchingPattern,
                statusCode,
                durationNanos,
                startedAt,
                controllerClass,
                handlerMethodName,
                request.getUserPrincipal() != null ? request.getUserPrincipal().getName() : null,
                List.of(),
                getClientIp(request),
                request.getHeader("User-Agent"),
                request.getContentLengthLong(),
                -1L,
                extractAndMaskHeaders(request),
                extractQueryParams(request),
                q.queryCount(),
                q.totalQueryMs(),
                unhandledException != null || statusCode >= 500,
                q.hasNPlusOne()
        );
    }

    private TraceIds resolveTraceIds(HttpServletRequest request) {
        String traceId = (String) request.getAttribute(HttpRequestCaptureFilter.TRACE_ID_ATTRIBUTE);
        String spanId = (String) request.getAttribute(HttpRequestCaptureFilter.SPAN_ID_ATTRIBUTE);

        if (isValid(traceId, 32, "0{32}") && isValid(spanId, 16, "0{16}")) {
            return new TraceIds(traceId, spanId);
        }

        if (traceProvider != null) {
            try {
                TraceContext ctx = traceProvider.currentContext();
                if (ctx != null) {
                    if (!isValid(traceId, 32, "0{32}") && isValid(ctx.traceId(), 32, "0{32}")) traceId = ctx.traceId();
                    if (!isValid(spanId, 16, "0{16}") && isValid(ctx.spanId(), 16, "0{16}")) spanId = ctx.spanId();
                }
            } catch (RuntimeException ignored) {
            }
        }

        if (!isValid(traceId, 32, "0{32}")) traceId = UUID.randomUUID().toString().replace("-", "");
        if (!isValid(spanId, 16, "0{16}")) spanId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);

        request.setAttribute(HttpRequestCaptureFilter.TRACE_ID_ATTRIBUTE, traceId);
        request.setAttribute(HttpRequestCaptureFilter.SPAN_ID_ATTRIBUTE, spanId);

        return new TraceIds(traceId, spanId);
    }

    private boolean isValid(String val, int len, String zeros) {
        return val != null && val.matches("[0-9a-fA-F]{" + len + "}") && !val.matches(zeros);
    }

    private Map<String, String> extractAndMaskHeaders(HttpServletRequest request) {
        Map<String, String> map = new LinkedHashMap<>();
        Enumeration<String> names = request.getHeaderNames();
        if (names != null) {
            while (names.hasMoreElements()) {
                String name = names.nextElement();
                map.put(name, containsAny(name, SENSITIVE_HEADER_PARTS) ? "[MASKED]" : request.getHeader(name));
            }
        }
        return map;
    }

    /**
     * Parses ONLY the URL query string. request.getParameterMap() would also parse
     * form-encoded request bodies, which can contain passwords.
     */
    private Map<String, String> extractQueryParams(HttpServletRequest request) {
        Map<String, String> map = new LinkedHashMap<>();
        String query = request.getQueryString();
        if (query == null || query.isBlank()) {
            return map;
        }
        for (String pair : query.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String name = decode(eq >= 0 ? pair.substring(0, eq) : pair);
            String value = eq >= 0 ? decode(pair.substring(eq + 1)) : "";
            String stored = containsAny(name, SENSITIVE_PARAM_PARTS) ? "[MASKED]" : value;
            map.merge(name, stored, (a, b) -> a + "," + b);
        }
        return map;
    }

    private static String decode(String s) {
        try {
            return URLDecoder.decode(s, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return s;
        }
    }

    private static boolean containsAny(String name, String[] parts) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String part : parts) {
            if (lower.contains(part)) return true;
        }
        return false;
    }

    private String getClientIp(HttpServletRequest request) {
        String fwd = request.getHeader("X-Forwarded-For");
        return (fwd != null && !fwd.isBlank()) ? fwd.split(",")[0].trim() : request.getRemoteAddr();
    }

    private record TraceIds(String traceId, String spanId) {
    }
}