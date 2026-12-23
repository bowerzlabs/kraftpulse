package com.bowerzlabs.kraftpulse.shared.enrichment;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks, per request: how many queries ran, how long they took in total, and which
 * SELECT statements repeated enough times to look like an N+1.
 * Module: sql-sniffer
 */
public class NPlusOneDetector {

    /** Safety valve so a missing finish() call can never leak memory. */
    private static final int MAX_TRACKED_REQUESTS = 5_000;

    /** Result for one finished request. repeatedQueries: normalized SQL -> executions. */
    public record RequestSummary(int queryCount, long totalQueryMs, Map<String, Integer> repeatedQueries) {

        public static final RequestSummary EMPTY = new RequestSummary(0, 0L, Map.of());

        public boolean hasNPlusOne() {
            return !repeatedQueries.isEmpty();
        }
    }

    private static final class RequestStats {
        final AtomicInteger queryCount = new AtomicInteger();
        final AtomicLong totalMs = new AtomicLong();
        final ConcurrentMap<String, AtomicInteger> selects = new ConcurrentHashMap<>();
    }

    private final int threshold;
    private final ConcurrentMap<String, RequestStats> byRequest = new ConcurrentHashMap<>();

    public NPlusOneDetector(int threshold) {
        this.threshold = Math.max(2, threshold);
    }

    /**
     * Records one executed statement.
     *
     * @return true once this SELECT has run at least {@code threshold} times in the request
     */
    public boolean record(String requestId, String normalizedSql, String operationType, long elapsedMs) {
        if (requestId == null) {
            return false;
        }
        if (byRequest.size() > MAX_TRACKED_REQUESTS) {
            byRequest.clear();
        }
        RequestStats stats = byRequest.computeIfAbsent(requestId, k -> new RequestStats());
        stats.queryCount.incrementAndGet();
        stats.totalMs.addAndGet(Math.max(0, elapsedMs));

        if (normalizedSql == null || !"SELECT".equals(operationType)) {
            return false;
        }
        int count = stats.selects.computeIfAbsent(normalizedSql, k -> new AtomicInteger()).incrementAndGet();
        return count >= threshold;
    }

    /** Call when the request ends. Releases the request's memory. */
    public RequestSummary finish(String requestId) {
        if (requestId == null) {
            return RequestSummary.EMPTY;
        }
        RequestStats stats = byRequest.remove(requestId);
        if (stats == null) {
            return RequestSummary.EMPTY;
        }
        Map<String, Integer> repeated = new LinkedHashMap<>();
        stats.selects.forEach((sql, count) -> {
            if (count.get() >= threshold) {
                repeated.put(sql, count.get());
            }
        });
        return new RequestSummary(stats.queryCount.get(), stats.totalMs.get(), repeated);
    }
}