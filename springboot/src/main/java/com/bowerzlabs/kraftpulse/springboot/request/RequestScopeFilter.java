package com.bowerzlabs.kraftpulse.springboot.request;

import com.bowerzlabs.kraftpulse.shared.context.RequestScope;
import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/**
 * Binds a request id to the thread so JDBC queries can be tied to the request,
 * and collects the N+1 summary when the request ends.
 * Register it with order HIGHEST_PRECEDENCE + 101 (just inside HttpRequestCaptureFilter).
 * Module: springboot-starter
 */
public class RequestScopeFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_ATTRIBUTE = "kraftpulse.requestId";
    /** Map<String, Integer>: normalized SQL -> number of executions. */
    public static final String N_PLUS_ONE_ATTRIBUTE = "kraftpulse.nPlusOne";

    private final NPlusOneDetector detector;
    private final String dashboardPath;

    public RequestScopeFilter(NPlusOneDetector detector, String dashboardPath) {
        this.detector = detector;
        this.dashboardPath = dashboardPath;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return dashboardPath != null && request.getRequestURI().startsWith(dashboardPath);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Object existing = request.getAttribute(REQUEST_ID_ATTRIBUTE);
        String requestId = existing instanceof String s ? s : UUID.randomUUID().toString();
        request.setAttribute(REQUEST_ID_ATTRIBUTE, requestId);
        RequestScope.set(requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            Map<String, Integer> repeated = detector.finish(requestId).repeatedQueries();
            if (!repeated.isEmpty()) {
                request.setAttribute(N_PLUS_ONE_ATTRIBUTE, repeated);
            }
            RequestScope.clear();
        }
    }
}