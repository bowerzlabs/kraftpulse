package com.bowerzlabs.kraftpulse.springboot.cache;

import org.springframework.cache.Cache;

import java.nio.ByteBuffer;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Decorates a Spring {@link Cache} and reports every operation. Behaviour is unchanged: results and
 * exceptions pass straight through, and a failure while recording is swallowed.
 *
 * <p>Hit and miss follow Spring's own meaning: a lookup that returns no value is a miss. For
 * {@code get(key, Callable)} the time spent inside the loader is not counted as cache time, so a
 * slow database call behind a miss does not show up as a slow cache.
 */
public final class KraftPulseCache implements Cache {

    private final Cache delegate;
    private final Supplier<CacheCaptureRecorder> recorder;
    private final String system;

    public KraftPulseCache(Cache delegate, Supplier<CacheCaptureRecorder> recorder) {
        this.delegate = delegate;
        this.recorder = recorder;
        this.system = CacheSystems.detect(delegate.getClass().getName(), nativeClassName(delegate));
    }

    public Cache delegate() {
        return delegate;
    }

    public String system() {
        return system;
    }

    @Override
    public String getName() {
        return delegate.getName();
    }

    @Override
    public Object getNativeCache() {
        return delegate.getNativeCache();
    }

    @Override
    public ValueWrapper get(Object key) {
        long start = System.nanoTime();
        try {
            ValueWrapper wrapper = delegate.get(key);
            boolean hit = wrapper != null;
            record("GET", key, hit ? 1 : 0, hit ? 0 : 1, start, hit ? sizeOf(wrapper.get()) : 0, null);
            return wrapper;
        } catch (RuntimeException e) {
            record("GET", key, 0, 0, start, 0, e); // a failed lookup is neither a hit nor a miss
            throw e;
        }
    }

    @Override
    public <T> T get(Object key, Class<T> type) {
        long start = System.nanoTime();
        try {
            T value = delegate.get(key, type);
            boolean hit = value != null;
            record("GET", key, hit ? 1 : 0, hit ? 0 : 1, start, hit ? sizeOf(value) : 0, null);
            return value;
        } catch (RuntimeException e) {
            record("GET", key, 0, 0, start, 0, e);
            throw e;
        }
    }

    @Override
    public <T> T get(Object key, Callable<T> valueLoader) {
        long start = System.nanoTime();
        AtomicBoolean loaded = new AtomicBoolean();
        long[] loaderNanos = {0};
        Callable<T> timedLoader = () -> {
            loaded.set(true);
            long loaderStart = System.nanoTime();
            try {
                return valueLoader.call();
            } finally {
                loaderNanos[0] += System.nanoTime() - loaderStart;
            }
        };
        try {
            T value = delegate.get(key, timedLoader);
            long cacheNanos = System.nanoTime() - start - loaderNanos[0];
            boolean hit = !loaded.get();
            recordNanos("GET", key, hit ? 1 : 0, hit ? 0 : 1, cacheNanos, hit ? sizeOf(value) : -1, null);
            return value;
        } catch (RuntimeException e) {
            recordNanos("GET", key, 0, 0, System.nanoTime() - start - loaderNanos[0], -1, e);
            throw e;
        }
    }

    @Override
    public CompletableFuture<?> retrieve(Object key) {
        long start = System.nanoTime();
        CompletableFuture<?> future = delegate.retrieve(key);
        future.whenComplete((value, error) -> {
            if (error != null) {
                record("GET", key, 0, 0, start, 0, unwrap(error));
            } else {
                boolean hit = value != null;
                record("GET", key, hit ? 1 : 0, hit ? 0 : 1, start, hit ? sizeOf(value) : 0, null);
            }
        });
        return future;
    }

    /** The duration includes the loader: an asynchronous load cannot be separated from the lookup. */
    @Override
    public <T> CompletableFuture<T> retrieve(Object key, Supplier<CompletableFuture<T>> valueLoader) {
        long start = System.nanoTime();
        AtomicBoolean loaded = new AtomicBoolean();
        CompletableFuture<T> future = delegate.retrieve(key, () -> {
            loaded.set(true);
            return valueLoader.get();
        });
        future.whenComplete((value, error) -> {
            if (error != null) {
                record("GET", key, 0, 0, start, -1, unwrap(error));
            } else {
                boolean hit = !loaded.get();
                record("GET", key, hit ? 1 : 0, hit ? 0 : 1, start, hit ? sizeOf(value) : -1, null);
            }
        });
        return future;
    }

    @Override
    public void put(Object key, Object value) {
        write("PUT", key, sizeOf(value), () -> delegate.put(key, value));
    }

    @Override
    public ValueWrapper putIfAbsent(Object key, Object value) {
        long start = System.nanoTime();
        try {
            ValueWrapper existing = delegate.putIfAbsent(key, value);
            record("PUT_IF_ABSENT", key, existing != null ? 1 : 0, 0, start, sizeOf(value), null);
            return existing;
        } catch (RuntimeException e) {
            record("PUT_IF_ABSENT", key, 0, 0, start, sizeOf(value), e);
            throw e;
        }
    }

    @Override
    public void evict(Object key) {
        write("EVICT", key, -1, () -> delegate.evict(key));
    }

    @Override
    public boolean evictIfPresent(Object key) {
        long start = System.nanoTime();
        try {
            boolean removed = delegate.evictIfPresent(key);
            record("EVICT", key, 0, 0, start, -1, null);
            return removed;
        } catch (RuntimeException e) {
            record("EVICT", key, 0, 0, start, -1, e);
            throw e;
        }
    }

    @Override
    public void clear() {
        write("CLEAR", null, -1, delegate::clear);
    }

    @Override
    public boolean invalidate() {
        long start = System.nanoTime();
        try {
            boolean hadEntries = delegate.invalidate();
            record("INVALIDATE", null, 0, 0, start, -1, null);
            return hadEntries;
        } catch (RuntimeException e) {
            record("INVALIDATE", null, 0, 0, start, -1, e);
            throw e;
        }
    }

    private void write(String action, Object key, long sizeBytes, Runnable operation) {
        long start = System.nanoTime();
        try {
            operation.run();
        } catch (RuntimeException e) {
            record(action, key, 0, 0, start, sizeBytes, e);
            throw e;
        }
        record(action, key, 0, 0, start, sizeBytes, null);
    }

    private void record(String action, Object key, long hits, long misses, long startNanos,
                        long sizeBytes, Throwable error) {
        recordNanos(action, key, hits, misses, System.nanoTime() - startNanos, sizeBytes, error);
    }

    private void recordNanos(String action, Object key, long hits, long misses, long durationNanos,
                             long sizeBytes, Throwable error) {
        try {
            CacheCaptureRecorder target = recorder.get();
            if (target != null) {
                target.record(system, delegate.getName(), action, key, hits, misses,
                        Math.max(0, durationNanos), sizeBytes, error);
            }
        } catch (RuntimeException ignored) {
            // never let observability break a cache call
        }
    }

    /** Only values whose size is cheap and certain are measured; everything else is -1 (unknown). */
    static long sizeOf(Object value) {
        if (value instanceof byte[] bytes) return bytes.length;
        if (value instanceof CharSequence text) return text.length();
        if (value instanceof ByteBuffer buffer) return buffer.remaining();
        return -1;
    }

    private static Throwable unwrap(Throwable error) {
        return error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
    }

    private static String nativeClassName(Cache cache) {
        try {
            Object nativeCache = cache.getNativeCache();
            return nativeCache == null ? "" : nativeCache.getClass().getName();
        } catch (RuntimeException e) {
            return "";
        }
    }
}