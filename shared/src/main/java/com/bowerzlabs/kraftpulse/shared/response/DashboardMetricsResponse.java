package com.bowerzlabs.kraftpulse.shared.response;

import java.time.Instant;
import java.util.List;

/** Time-bucketed metrics plus top-N lists for the dashboard. Mirrors DashboardMetrics in the UI. */
public record DashboardMetricsResponse(
        Instant from,
        Instant to,
        List<RequestBucket> requests,
        List<DurationBucket> requestDuration,
        DurationSummary requestDurationSummary,
        List<ExceptionBucket> exceptions,
        long affectedUsers,
        List<JobBucket> jobs,
        List<DurationBucket> jobDuration,
        DurationSummary jobDurationSummary,
        List<SlowRoute> slowRoutes,
        List<SlowQuery> slowQueries,
        List<ExceptionRow> topExceptions
) {
    public record RequestBucket(Instant ts, long ok, long clientError, long serverError) {}
    public record ExceptionBucket(Instant ts, long handled, long unhandled) {}
    public record JobBucket(Instant ts, long processed, long failed, long released) {}
    public record DurationBucket(Instant ts, double avg, double p95) {}
    public record DurationSummary(double minMs, double maxMs, double avgMs, double p95Ms) {}

    /** traceId is the slowest request for the route, so the row can link to its detail page. */
    public record SlowRoute(String method, String route, String handler, long count, long slowestMs, double avgMs, String traceId) {}

    /** id is the slowest execution of the query. */
    public record SlowQuery(String query, String location, long count, long slowestMs, double avgMs, String id) {}

    /** kind is "request" or "job"; refId is a traceId or a job event id respectively. */
    public record ExceptionRow(String kind, String title, String location, long count, Instant latest, String refId) {}
}