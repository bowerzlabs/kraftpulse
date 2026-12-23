package com.bowerzlabs.kraftpulse.shared.response.requests;

import com.bowerzlabs.kraftpulse.shared.constants.HttpMethod;
import com.bowerzlabs.kraftpulse.shared.model.ApplicationInboundHttpRequestEvent;
import com.bowerzlabs.kraftpulse.shared.response.exceptions.ExceptionSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.outbound.OutboundHttpEventDetailResponse;
import com.bowerzlabs.kraftpulse.shared.response.outbound.OutboundHttpEventSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.query.ApplicationQueryEventSummary;
import com.bowerzlabs.kraftpulse.shared.response.security.SecurityInfo;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public record InboundHttpEventDetailResponse(
        String traceId,
        String spanId,
        HttpMethod method,
        String path,
        String route,
        Integer statusCode,
        long durationMs,
        Instant startedAt,
        Instant completedAt,
        ClientInfo client,
        SecurityInfo security,
        ControllerInfo controller,
        List<WaterfallNode> waterfall,
        DatabaseSummary database,
        List<ApplicationQueryEventSummary> queries,
        // CHANGED: was List<OutboundCallResponse>. Full details are embedded so the UI can expand a call
        // without another request. The store caps how many are loaded per request.
        List<OutboundHttpEventDetailResponse> outboundCalls,
        RequestErrorResponse error,
        List<ExceptionSummaryResponse> exceptions,
        PerformanceSummary performance,
        Map<String, String> attributes
) {
    public static InboundHttpEventDetailResponse fromEvent(
            ApplicationInboundHttpRequestEvent event,
            List<ExceptionSummaryResponse> exceptions
    ) {
        return fromEvent(event, exceptions, List.of(), List.of());
    }

    public static InboundHttpEventDetailResponse fromEvent(
            ApplicationInboundHttpRequestEvent event,
            List<ExceptionSummaryResponse> exceptions,
            List<ApplicationQueryEventSummary> queries
    ) {
        return fromEvent(event, exceptions, queries, List.of());
    }

    public static InboundHttpEventDetailResponse fromEvent(
            ApplicationInboundHttpRequestEvent event,
            List<ExceptionSummaryResponse> exceptions,
            List<ApplicationQueryEventSummary> queries,
            List<OutboundHttpEventDetailResponse> outboundCalls
    ) {
        List<ApplicationQueryEventSummary> safeQueries = queries != null ? queries : List.of();
        List<OutboundHttpEventDetailResponse> safeOutbound = outboundCalls != null ? outboundCalls : List.of();
        int slowCount = (int) safeQueries.stream().filter(ApplicationQueryEventSummary::isSlow).count();

        Instant startedAt = event.startedAt() != null ? event.startedAt() : event.metadata().timestamp();
        Instant completedAt = startedAt.plusMillis(event.durationMs());

        ClientInfo client = new ClientInfo(
                event.clientIp(),
                event.userAgent(),
                null,
                null
        );

        SecurityInfo security = new SecurityInfo(
                event.authenticatedUser() != null && !event.authenticatedUser().isBlank(),
                event.authenticatedUser(),
                event.roles() != null ? event.roles() : List.of(),
                null
        );

        ControllerInfo controller = new ControllerInfo(
                event.controllerClass(),
                event.handlerMethod()
        );

        // Outbound time: the sum of call durations, capped at the request's own duration because calls
        // made in parallel can add up to more than the request took.
        long outboundMs = Math.min(
                safeOutbound.stream().mapToLong(OutboundHttpEventDetailResponse::durationMs).sum(),
                event.durationMs());

        List<String> criticalPath = new ArrayList<>();
        criticalPath.add("HTTP Inbound");
        criticalPath.add(event.controllerClass() != null ? event.controllerClass() : "Controller");
        if (!safeOutbound.isEmpty()) {
            criticalPath.add("Outbound HTTP");
        }

        PerformanceSummary performance = new PerformanceSummary(
                event.durationMs(),
                event.queryDurationMs(),
                outboundMs,
                0L,
                Math.max(0, event.durationMs() - event.queryDurationMs() - outboundMs),
                event.durationMs(),
                criticalPath,
                event.durationMs() > 1000
        );

        // Adjust constructor arguments to match your DatabaseSummary record definition
        DatabaseSummary database = new DatabaseSummary(
                event.queryCount(),
                event.queryDurationMs(),
                slowCount,
                List.of()
        );

        RequestErrorResponse error = event.hasException() && !exceptions.isEmpty() ? new RequestErrorResponse(
                exceptions.get(0).exceptionType(),
                exceptions.get(0).message(),
                null,
                event.controllerClass(),
                event.handlerMethod(),
                (int) exceptions.get(0).occurrenceCount(),
                exceptions.get(0).lastSeen().toString(),
                exceptions.get(0).lastSeen().toString()
        ) : null;

        String requestSpanId = event.metadata().spanId() != null ? event.metadata().spanId() : "span-1";

        List<WaterfallNode> waterfall = new ArrayList<>();
        waterfall.add(new WaterfallNode(
                requestSpanId,
                null,
                "HTTP",
                event.path(),
                event.durationMs(),
                0,
                Map.of(),
                List.of()
        ));

        // One bar per outbound call, positioned by when it started relative to the request.
        for (OutboundHttpEventDetailResponse call : safeOutbound) {
            long offset = Math.max(0, Duration.between(startedAt, call.timestamp()).toMillis());
            String path = OutboundHttpEventSummaryResponse.pathOf(
                    call.uriTemplate() != null ? call.uriTemplate() : call.url());
            waterfall.add(new WaterfallNode(
                    call.spanId() != null ? call.spanId() : "outbound-" + call.id(),
                    call.parentSpanId() != null ? call.parentSpanId() : requestSpanId,
                    "OUTBOUND",
                    call.httpMethod() + " " + call.host() + path,
                    call.durationMs(),
                    (int) Math.min(offset, Integer.MAX_VALUE),
                    Map.of(
                            "host", nullToEmpty(call.host()),
                            "status", String.valueOf(call.statusCode()),
                            "client", nullToEmpty(call.clientType())
                    ),
                    List.of()
            ));
        }

        return new InboundHttpEventDetailResponse(
                event.metadata().traceId(),
                event.metadata().spanId(),
                event.method(),
                event.path(),
                event.matchingPattern(),
                event.statusCode(),
                event.durationMs(),
                startedAt,
                completedAt,
                client,
                security,
                controller,
                waterfall,
                database,
                safeQueries,
                safeOutbound,
                error,
                exceptions,
                performance,
                Map.of()
        );
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}