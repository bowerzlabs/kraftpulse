package com.bowerzlabs.kraftpulse.springboot.web;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationExceptionEvent;
import com.bowerzlabs.kraftpulse.shared.response.DashboardMetricsResponse;
import com.bowerzlabs.kraftpulse.shared.response.jobs.ScheduledJobSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.requests.InboundHttpEventSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import com.bowerzlabs.kraftpulse.shared.response.DashboardMetricsResponse.*;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Buckets requests, jobs and exceptions into fixed time slots and builds the top-N lists.
 * Exceptions = requests that hit an exception + failed jobs. "Handled" is always 0 for now,
 * because captured events don't record whether the exception was handled.
 */
public class DashboardMetricsService {

    // Upper bound on rows read per call; see the note about moving aggregation into the store.
    private static final int FETCH_LIMIT = 50_000;
    private static final int TOP_ROUTES = 5;
    private static final int TOP_QUERIES = 5;
    private static final int TOP_EXCEPTIONS = 6;

    private enum Range {
        H1("1h", Duration.ofHours(1), Duration.ofMinutes(1)),
        H6("6h", Duration.ofHours(6), Duration.ofMinutes(5)),
        H24("24h", Duration.ofHours(24), Duration.ofMinutes(15)),
        D7("7d", Duration.ofDays(7), Duration.ofHours(2)),
        D14("14d", Duration.ofDays(14), Duration.ofHours(4)),
        D30("30d", Duration.ofDays(30), Duration.ofHours(8));

        final String key;
        final Duration window;
        final Duration bucket;

        Range(String key, Duration window, Duration bucket) {
            this.key = key;
            this.window = window;
            this.bucket = bucket;
        }

        static Range parse(String key) {
            for (Range r : values()) if (r.key.equalsIgnoreCase(key)) return r;
            throw new IllegalArgumentException("Unsupported range '" + key + "'. Use 1h, 6h, 24h, 7d, 14d or 30d.");
        }
    }

    private final KraftPulseEventStore store;

    public DashboardMetricsService(KraftPulseEventStore store) {
        this.store = store;
    }

    public DashboardMetricsResponse compute(String rangeKey) {
        Range range = Range.parse(rangeKey);
        Instant now = Instant.now();

        long bucketMs = range.bucket.toMillis();
        int n = (int) (range.window.toMillis() / bucketMs);
        long startMs = ((now.toEpochMilli() / bucketMs) + 1) * bucketMs - n * bucketMs; // last bucket contains "now"
        Instant from = Instant.ofEpochMilli(startMs);

        long[] ok = new long[n], clientErr = new long[n], serverErr = new long[n];
        long[] excUnhandled = new long[n], processed = new long[n], failed = new long[n];
        List<List<Long>> reqDurations = emptyBuckets(n);
        List<List<Long>> jobDurations = emptyBuckets(n);
        Set<String> affectedUsers = new HashSet<>();

        List<InboundHttpEventSummaryResponse> reqs = store.requestsSince(from, FETCH_LIMIT).content();
        for (InboundHttpEventSummaryResponse e : reqs) {
            int i = index(e.timestamp(), startMs, bucketMs, n);
            if (i < 0) continue;
            int status = e.statusCode() == null ? 200 : e.statusCode();
            if (status >= 500) serverErr[i]++;
            else if (status >= 400) clientErr[i]++;
            else ok[i]++;
            reqDurations.get(i).add(e.durationMs());
            if (e.hasException()) {
                excUnhandled[i]++;
                if (e.authenticatedUser() != null) affectedUsers.add(e.authenticatedUser());
            }
        }

        List<ScheduledJobSummaryResponse> jobRows = store.recentScheduledJobs(FETCH_LIMIT).stream()
                .filter(j -> j.timestamp() != null && !j.timestamp().isBefore(from))
                .toList();
        for (ScheduledJobSummaryResponse j : jobRows) {
            int i = index(j.timestamp(), startMs, bucketMs, n);
            if (i < 0) continue;
            if (j.error()) {
                failed[i]++;
                excUnhandled[i]++;
            } else {
                processed[i]++;
            }
            jobDurations.get(i).add(j.durationMs());
        }

        List<RequestBucket> requests = new ArrayList<>(n);
        List<ExceptionBucket> exceptions = new ArrayList<>(n);
        List<JobBucket> jobs = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Instant ts = Instant.ofEpochMilli(startMs + i * bucketMs);
            requests.add(new RequestBucket(ts, ok[i], clientErr[i], serverErr[i]));
            exceptions.add(new ExceptionBucket(ts, 0, excUnhandled[i]));
            jobs.add(new JobBucket(ts, processed[i], failed[i], 0));
        }

        return new DashboardMetricsResponse(
                from, now,
                requests, durationBuckets(reqDurations, startMs, bucketMs), summarize(reqDurations),
                exceptions, affectedUsers.size(),
                jobs, durationBuckets(jobDurations, startMs, bucketMs), summarize(jobDurations),
                slowRoutes(reqs, from), slowQueries(from), topExceptions(reqs, jobRows, from)
        );
    }

    // ---------------------------------------------------------------- top-N lists

    private static List<SlowRoute> slowRoutes(List<InboundHttpEventSummaryResponse> reqs, Instant from) {
        Map<String, Acc> groups = new HashMap<>();
        for (InboundHttpEventSummaryResponse e : reqs) {
            if (e.timestamp() == null || e.timestamp().isBefore(from)) continue;
            String method = e.method() != null ? e.method().name() : "GET";
            String route = firstNonBlank(e.matchingPattern(), e.path());
            groups.computeIfAbsent(method + ' ' + route, k -> new Acc(method, route, handlerLabel(e.controllerClass(), e.handlerMethod())))
                    .add(e.durationMs(), e.eventId(), e.timestamp());
        }
        return groups.values().stream()
                .sorted(Comparator.comparingLong((Acc a) -> a.slowestMs).reversed())
                .limit(TOP_ROUTES)
                .map(a -> new SlowRoute(a.kind, a.title, a.detail, a.count, a.slowestMs, a.avg(), a.slowestRef))
                .toList();
    }

    private List<SlowQuery> slowQueries(Instant from) {
        return store.slowestQueries(from, TOP_QUERIES).stream()
                .map(q -> new SlowQuery(q.query(), q.location(), q.count(), q.slowestMs(), q.avgMs(), q.slowestId()))
                .toList();
    }

    private List<ExceptionRow> topExceptions(List<InboundHttpEventSummaryResponse> reqs,
                                             List<ScheduledJobSummaryResponse> jobRows, Instant from) {
        // Preferred: stored exception events, which carry the real exception class and origin.
        List<ApplicationExceptionEvent> stored = store.recentExceptions(from, 500);
        if (!stored.isEmpty()) {
            return stored.stream()
                    .sorted(Comparator.comparingLong(ApplicationExceptionEvent::occurrenceCount).reversed()
                            .thenComparing(ApplicationExceptionEvent::lastSeen, Comparator.nullsLast(Comparator.reverseOrder())))
                    .limit(TOP_EXCEPTIONS)
                    .map(e -> new ExceptionRow(
                            e.handlerName() != null && e.handlerName().startsWith("job:") ? "job" : "request",
                            e.simpleName(), originOf(e), e.occurrenceCount(), e.lastSeen(), e.id()))
                    .toList();
        }

        // Fallback while the store has no exception read: derive rows from requests and failed jobs.
        Map<String, Acc> groups = new HashMap<>();
        for (InboundHttpEventSummaryResponse e : reqs) {
            if (!e.hasException() || e.timestamp() == null || e.timestamp().isBefore(from)) continue;
            String method = e.method() != null ? e.method().name() : "GET";
            String title = method + ' ' + firstNonBlank(e.matchingPattern(), e.path());
            groups.computeIfAbsent("request|" + title, k -> new Acc("request", title, handlerLabel(e.controllerClass(), e.handlerMethod())))
                    .add(0, null, e.timestamp());
        }
        for (ScheduledJobSummaryResponse j : jobRows) {
            if (!j.error()) continue;
            groups.computeIfAbsent("job|" + j.jobName(), k -> new Acc("job", j.jobName(), j.executionType() + " job"))
                    .add(0, null, j.timestamp());
        }
        return groups.values().stream()
                .sorted(Comparator.comparingLong((Acc a) -> a.count).reversed()
                        .thenComparing(a -> a.latest, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(TOP_EXCEPTIONS)
                .map(a -> new ExceptionRow(a.kind, a.title, a.detail, a.count, a.latest, a.latestRef))
                .toList();
    }

    /** One group of events: running count, total, slowest and most recent occurrence. */
    private static final class Acc {
        final String kind, title, detail;
        long count, totalMs, slowestMs;
        String slowestRef, latestRef;
        Instant latest;

        Acc(String kind, String title, String detail) {
            this.kind = kind;
            this.title = title;
            this.detail = detail;
        }

        void add(long durationMs, String ref, Instant ts) {
            count++;
            totalMs += durationMs;
            if (durationMs >= slowestMs) {
                slowestMs = durationMs;
                slowestRef = ref;
            }
            if (ts != null && (latest == null || ts.isAfter(latest))) {
                latest = ts;
                latestRef = ref;
            }
        }

        double avg() {
            return count == 0 ? 0 : (double) totalMs / count;
        }
    }

    private static String originOf(ApplicationExceptionEvent e) {
        return e.originClass() + "#" + e.originMethod() + (e.lineNumber() >= 0 ? ":" + e.lineNumber() : "");
    }

    private static String handlerLabel(String controllerClass, String handlerMethod) {
        return controllerClass == null ? null : controllerClass + (handlerMethod != null ? "@" + handlerMethod : "");
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : (b != null ? b : "unknown");
    }

    // ---------------------------------------------------------------- bucketing helpers

    private static int index(Instant t, long startMs, long bucketMs, int n) {
        if (t == null) return -1;
        long i = (t.toEpochMilli() - startMs) / bucketMs;
        return t.toEpochMilli() < startMs || i >= n ? -1 : (int) i;
    }

    private static List<List<Long>> emptyBuckets(int n) {
        List<List<Long>> buckets = new ArrayList<>(n);
        for (int i = 0; i < n; i++) buckets.add(new ArrayList<>());
        return buckets;
    }

    private static List<DurationBucket> durationBuckets(List<List<Long>> buckets, long startMs, long bucketMs) {
        List<DurationBucket> out = new ArrayList<>(buckets.size());
        for (int i = 0; i < buckets.size(); i++) {
            List<Long> d = buckets.get(i);
            out.add(new DurationBucket(Instant.ofEpochMilli(startMs + i * bucketMs), average(d), percentile95(d)));
        }
        return out;
    }

    private static DurationSummary summarize(List<List<Long>> buckets) {
        List<Long> all = buckets.stream().flatMap(List::stream).toList();
        if (all.isEmpty()) return new DurationSummary(0, 0, 0, 0);
        return new DurationSummary(Collections.min(all), Collections.max(all), average(all), percentile95(all));
    }

    private static double average(List<Long> values) {
        return values.stream().mapToLong(Long::longValue).average().orElse(0.0);
    }

    private static double percentile95(List<Long> values) {
        if (values.isEmpty()) return 0.0;
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get((int) Math.ceil(0.95 * sorted.size()) - 1);
    }
}