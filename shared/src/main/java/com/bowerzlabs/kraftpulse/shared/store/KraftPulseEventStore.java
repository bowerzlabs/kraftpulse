package com.bowerzlabs.kraftpulse.shared.store;

import com.bowerzlabs.kraftpulse.shared.model.*;
import com.bowerzlabs.kraftpulse.shared.response.PagedTelemetryResponse;
import com.bowerzlabs.kraftpulse.shared.response.exceptions.ExceptionSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.jobs.ScheduledJobSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.outbound.OutboundHttpEventSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.query.ApplicationQueryEventSummary;
import com.bowerzlabs.kraftpulse.shared.response.query.SlowQueryStat;
import com.bowerzlabs.kraftpulse.shared.response.requests.InboundHttpEventDetailResponse;
import com.bowerzlabs.kraftpulse.shared.response.requests.InboundHttpEventSummaryResponse;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface KraftPulseEventStore extends AutoCloseable {

    void saveRequest(ApplicationInboundHttpRequestEvent event);

    PagedTelemetryResponse<InboundHttpEventSummaryResponse> recentRequests(Instant since, int limit);

    /**
     * Same as {@link #recentRequests} but without the small page cap, for dashboard aggregation.
     * Backends should override this with a higher limit.
     */
    default PagedTelemetryResponse<InboundHttpEventSummaryResponse> requestsSince(Instant since, int limit) {
        return recentRequests(since, limit);
    }

    /**
     * One page of request summaries, newest first, for the Requests page. Pages are 1-based.
     *
     * @param method HTTP method to match, or null for all
     * @param status "2xx", "3xx", "4xx", "5xx" or "error" (4xx/5xx or an exception), or null for all
     * @param search substring of the request path, or null for all
     */
    default PagedTelemetryResponse<InboundHttpEventSummaryResponse> recentRequestsPage(
            int page, int size, String method, String status, String search) {
        return recentRequests(null, size);
    }

    Optional<InboundHttpEventDetailResponse> requestByEventId(String eventId);

    void saveException(ApplicationExceptionEvent event);

    /**
     * Exceptions last seen at or after {@code since}, most recently seen first. Each event is one
     * fingerprint, with firstSeen / lastSeen / occurrenceCount already merged by the store.
     * Backends should override this; the default returns nothing.
     */
    default List<ApplicationExceptionEvent> recentExceptions(Instant since, int limit) {
        return List.of();
    }

    void saveLifecycle(ApplicationLifecycleEvent event);

    void saveScheduledJob(ApplicationJobScheduledJobEvent event);

    void saveOutbound(ApplicationOutboundHttpRequestEvent event);

    /** Saves a batch. Backends should override this with a single transaction. */
    default void saveAll(List<ApplicationOutboundHttpRequestEvent> events) {
        events.forEach(this::saveOutbound);
    }

    /** Calls made for one incoming request, oldest first. */
    List<ApplicationOutboundHttpRequestEvent> findByRequestId(String requestId);

    Optional<ApplicationOutboundHttpRequestEvent> findOutboundById(String id);

    /** Newest first. */
    List<OutboundHttpEventSummaryResponse> recent(int limit);

    List<ScheduledJobSummaryResponse> recentScheduledJobs(int limit);

    void saveQuery(ApplicationQueryEvent event);

    default void saveQueries(List<ApplicationQueryEvent> events) {
        events.forEach(this::saveQuery);
    }

    default List<ApplicationQueryEvent> queriesByRequestId(String requestId) {
        return List.of();
    }

    /**
     * The slowest normalized queries since {@code since}, slowest first, aggregated per query
     * (a GROUP BY on the normalized text). Backends should override this; the default returns nothing.
     */
    default List<SlowQueryStat> slowestQueries(Instant since, int limit) {
        return List.of();
    }

    // ------------------------------------------------------------------ list screens
    // Each returns one 1-based page, newest first unless noted. Backends should override all of these;
    // the defaults return empty pages so other stores keep compiling.

    /** @param status "success" or "failed"; @param type execution type such as CRON or ASYNC; @param search job name */
    default PagedTelemetryResponse<ScheduledJobSummaryResponse> scheduledJobsPage(
            int page, int size, String status, String type, String search) {
        return PagedTelemetryResponse.of(List.of(), page, size, 0L);
    }

    default Optional<ApplicationJobScheduledJobEvent> findScheduledJobById(String id) {
        return Optional.empty();
    }

    /** @param status "2xx", "3xx", "4xx", "5xx" or "error"; @param search host, URL or target service */
    default PagedTelemetryResponse<OutboundHttpEventSummaryResponse> outboundPage(
            int page, int size, String method, String status, String search) {
        return PagedTelemetryResponse.of(List.of(), page, size, 0L);
    }

    /** @param kind "request" or "job"; @param sort "recent" (default) or "count" */
    default PagedTelemetryResponse<ExceptionSummaryResponse> exceptionsPage(
            int page, int size, String kind, String sort, String search) {
        return PagedTelemetryResponse.of(List.of(), page, size, 0L);
    }

    /** One exception fingerprint including its stack trace. */
    default Optional<ApplicationExceptionEvent> findExceptionById(String id) {
        return Optional.empty();
    }

    /** @param operation SELECT, INSERT, UPDATE or DELETE; @param flag "slow", "nplus1" or "error" */
    default PagedTelemetryResponse<ApplicationQueryEventSummary> queriesPage(
            int page, int size, String operation, String flag, String search) {
        return PagedTelemetryResponse.of(List.of(), page, size, 0L);
    }

    default Optional<ApplicationQueryEvent> findQueryById(String id) {
        return Optional.empty();
    }

    void applyRetention(long maxAgeHours, long maxEvents);

    @Override
    void close();
}