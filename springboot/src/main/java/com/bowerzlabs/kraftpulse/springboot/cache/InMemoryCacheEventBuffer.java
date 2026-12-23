package com.bowerzlabs.kraftpulse.springboot.cache;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationCacheEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Per-cache counters since startup plus the most recent events, all in memory. Counters see every
 * operation, so hit ratios are exact even when events are later sampled before being stored.
 */
public final class InMemoryCacheEventBuffer implements CacheEventSink {

    /** Counters for one cache. Evictions include CLEAR and INVALIDATE. */
    public record CacheStats(String cacheSystem, String cacheName, long calls, long hits, long misses,
                             double hitRatio, long puts, long evictions, long errors, double avgMicros) {
    }

    private static final class Counters {
        final LongAdder calls = new LongAdder();
        final LongAdder hits = new LongAdder();
        final LongAdder misses = new LongAdder();
        final LongAdder puts = new LongAdder();
        final LongAdder evictions = new LongAdder();
        final LongAdder errors = new LongAdder();
        final LongAdder nanos = new LongAdder();
    }

    private final int capacity;
    private final ArrayDeque<ApplicationCacheEvent> recent;
    private final ConcurrentMap<String, Counters> counters = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String[]> names = new ConcurrentHashMap<>();

    public InMemoryCacheEventBuffer(int capacity) {
        this.capacity = Math.max(1, capacity);
        this.recent = new ArrayDeque<>(this.capacity);
    }

    @Override
    public void accept(ApplicationCacheEvent event, long durationNanos) {
        String key = event.cacheSystem() + '\u0000' + event.cacheName();
        names.putIfAbsent(key, new String[]{event.cacheSystem(), event.cacheName()});
        Counters c = counters.computeIfAbsent(key, k -> new Counters());

        c.calls.increment();
        c.hits.add(event.hitCount());
        c.misses.add(event.missCount());
        c.nanos.add(durationNanos);
        if (event.errorType() != null) {
            c.errors.increment();
        }
        switch (event.action()) {
            case "PUT", "PUT_IF_ABSENT" -> c.puts.increment();
            case "EVICT", "CLEAR", "INVALIDATE" -> c.evictions.increment();
            default -> { }
        }

        synchronized (this) {
            if (recent.size() >= capacity) {
                recent.pollFirst();
            }
            recent.addLast(event);
        }
    }

    public List<CacheStats> stats() {
        List<CacheStats> out = new ArrayList<>();
        counters.forEach((key, c) -> {
            String[] name = names.get(key);
            long hits = c.hits.sum();
            long misses = c.misses.sum();
            long calls = c.calls.sum();
            out.add(new CacheStats(
                    name[0], name[1], calls, hits, misses,
                    hits + misses == 0 ? 0 : (double) hits / (hits + misses),
                    c.puts.sum(), c.evictions.sum(), c.errors.sum(),
                    calls == 0 ? 0 : c.nanos.sum() / 1000.0 / calls));
        });
        out.sort(Comparator.comparing(CacheStats::cacheSystem).thenComparing(CacheStats::cacheName));
        return out;
    }

    /** Newest first. */
    public synchronized List<ApplicationCacheEvent> recent(int limit) {
        List<ApplicationCacheEvent> out = new ArrayList<>();
        var iterator = recent.descendingIterator();
        while (iterator.hasNext() && out.size() < limit) {
            out.add(iterator.next());
        }
        return out;
    }
}