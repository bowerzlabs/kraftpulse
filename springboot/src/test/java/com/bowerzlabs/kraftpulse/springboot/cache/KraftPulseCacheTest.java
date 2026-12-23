package com.bowerzlabs.kraftpulse.springboot.cache;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationCacheEvent;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.cache.support.SimpleValueWrapper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KraftPulseCacheTest {

    private final CapturingSink sink = new CapturingSink();
    private final CacheCaptureRecorder recorder =
            new CacheCaptureRecorder("shop", null, CacheKeyMode.FULL, 120, List.of(sink));
    private final ConcurrentMapCache underlying = new ConcurrentMapCache("users");
    private final KraftPulseCache cache = new KraftPulseCache(underlying, () -> recorder);

    // ---- it is still the same cache ----

    @Test
    void behavesLikeTheCacheItWraps() {
        cache.put("k", "v");

        assertThat(cache.getName()).isEqualTo("users");
        assertThat(cache.getNativeCache()).isSameAs(underlying.getNativeCache());
        assertThat(underlying.get("k").get()).isEqualTo("v");
        assertThat(cache.get("k").get()).isEqualTo("v");
        assertThat(cache.delegate()).isSameAs(underlying);
    }

    @Test
    void recognisesTheProvider() {
        assertThat(cache.system()).isEqualTo(CacheSystems.CONCURRENT_MAP);
    }

    // ---- reads ----

    @Test
    void aLookupWithNoValueIsAMiss() {
        assertThat(cache.get("nope")).isNull();

        ApplicationCacheEvent event = sink.last();
        assertThat(event.action()).isEqualTo("GET");
        assertThat(event.cacheName()).isEqualTo("users");
        assertThat(event.cacheSystem()).isEqualTo(CacheSystems.CONCURRENT_MAP);
        assertThat(event.key()).isEqualTo("nope");
        assertThat(event.hitCount()).isZero();
        assertThat(event.missCount()).isEqualTo(1);
        assertThat(event.isHit()).isFalse();
        assertThat(event.errorType()).isNull();
    }

    @Test
    void aLookupWithAValueIsAHitAndMeasuresTextSize() {
        underlying.put("k", "abcd");

        assertThat(cache.get("k").get()).isEqualTo("abcd");

        ApplicationCacheEvent event = sink.last();
        assertThat(event.hitCount()).isEqualTo(1);
        assertThat(event.missCount()).isZero();
        assertThat(event.isHit()).isTrue();
        assertThat(event.sizeBytes()).isEqualTo(4);
    }

    @Test
    void aTypedLookupIsRecordedLikeAPlainOne() {
        underlying.put("k", "v");

        assertThat(cache.get("k", String.class)).isEqualTo("v");
        assertThat(cache.get("absent", String.class)).isNull();

        assertThat(sink.events).extracting(ApplicationCacheEvent::isHit).containsExactly(true, false);
    }

    @Test
    void aLoaderThatRunsMeansMiss_AndItsTimeIsNotCacheTime() {
        String value = cache.get("k", () -> {
            Thread.sleep(200);
            return "loaded";
        });

        assertThat(value).isEqualTo("loaded");
        ApplicationCacheEvent event = sink.last();
        assertThat(event.missCount()).isEqualTo(1);
        assertThat(event.isHit()).isFalse();
        // the 200 ms belongs to the application's loader, not to the cache
        assertThat(sink.lastNanos()).isLessThan(TimeUnit.MILLISECONDS.toNanos(100));
    }

    @Test
    void aLoaderThatDoesNotRunMeansHit() {
        underlying.put("k", "cached");
        AtomicBoolean called = new AtomicBoolean();

        String value = cache.get("k", () -> {
            called.set(true);
            return "loaded";
        });

        assertThat(value).isEqualTo("cached");
        assertThat(called).isFalse();
        assertThat(sink.last().hitCount()).isEqualTo(1);
        assertThat(sink.last().isHit()).isTrue();
    }

    @Test
    void bytesAreMeasuredExactly() {
        underlying.put("blob", new byte[]{1, 2, 3});

        cache.get("blob");

        assertThat(sink.last().sizeBytes()).isEqualTo(3);
    }

    @Test
    void sizeIsUnknownForObjectsThatCannotBeMeasuredCheaply() {
        cache.put("k", Map.of("a", 1));

        assertThat(sink.last().sizeBytes()).isEqualTo(-1);
    }

    // ---- writes ----

    @Test
    void putIsRecordedWithThePayloadSize() {
        cache.put("blob", new byte[]{1, 2, 3, 4, 5});

        ApplicationCacheEvent event = sink.last();
        assertThat(event.action()).isEqualTo("PUT");
        assertThat(event.key()).isEqualTo("blob");
        assertThat(event.hitCount()).isZero();
        assertThat(event.missCount()).isZero();
        assertThat(event.sizeBytes()).isEqualTo(5);
    }

    @Test
    void putIfAbsentOnANewKeyStoresItAndReportsNoExistingValue() {
        assertThat(cache.putIfAbsent("k", "v")).isNull();

        assertThat(sink.last().action()).isEqualTo("PUT_IF_ABSENT");
        assertThat(sink.last().hitCount()).isZero();
        assertThat(underlying.get("k").get()).isEqualTo("v");
    }

    @Test
    void putIfAbsentOnAnExistingKeyReportsTheExistingValueAsAHit() {
        underlying.put("k", "old");

        assertThat(cache.putIfAbsent("k", "new").get()).isEqualTo("old");

        assertThat(sink.last().hitCount()).isEqualTo(1);
        assertThat(underlying.get("k").get()).isEqualTo("old");
    }

    // ---- removals ----

    @Test
    void evictRemovesTheKeyAndIsRecorded() {
        underlying.put("k", "v");

        cache.evict("k");

        assertThat(underlying.get("k")).isNull();
        assertThat(sink.last().action()).isEqualTo("EVICT");
        assertThat(sink.last().key()).isEqualTo("k");
    }

    @Test
    void evictIfPresentReturnsWhatTheCacheReturns() {
        underlying.put("k", "v");

        assertThat(cache.evictIfPresent("k")).isTrue();
        assertThat(cache.evictIfPresent("k")).isFalse();

        assertThat(sink.actions()).containsExactly("EVICT", "EVICT");
    }

    @Test
    void clearIsRecordedAgainstAllKeys() {
        underlying.put("a", 1);
        underlying.put("b", 2);

        cache.clear();

        assertThat(underlying.getNativeCache()).isEmpty();
        assertThat(sink.last().action()).isEqualTo("CLEAR");
        assertThat(sink.last().key()).isEqualTo("*");
    }

    @Test
    void invalidateReturnsWhatTheCacheReturns() {
        underlying.put("a", 1);

        assertThat(cache.invalidate()).isTrue();
        assertThat(cache.invalidate()).isFalse();

        assertThat(sink.actions()).containsExactly("INVALIDATE", "INVALIDATE");
    }

    // ---- failures ----

    @Test
    void aFailingCacheIsRecordedAsAnErrorAndTheExceptionStillReachesTheCaller() {
        KraftPulseCache broken = new KraftPulseCache(new BrokenCache(), () -> recorder);

        assertThatThrownBy(() -> broken.get("k"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("redis down");

        ApplicationCacheEvent event = sink.last();
        assertThat(event.errorType()).isEqualTo("java.lang.IllegalStateException");
        assertThat(event.errorMessage()).isEqualTo("redis down");
        // a failed lookup says nothing about whether the key exists
        assertThat(event.hitCount()).isZero();
        assertThat(event.missCount()).isZero();
        assertThat(event.isHit()).isFalse();
    }

    @Test
    void aFailingWriteIsRecordedAndRethrown() {
        Cache failing = new ConcurrentMapCache("broken") {
            @Override
            public void put(Object key, Object value) {
                throw new IllegalStateException("write refused");
            }
        };
        KraftPulseCache wrapped = new KraftPulseCache(failing, () -> recorder);

        assertThatThrownBy(() -> wrapped.put("k", "v")).hasMessage("write refused");

        assertThat(sink.last().action()).isEqualTo("PUT");
        assertThat(sink.last().errorMessage()).isEqualTo("write refused");
    }

    @Test
    void anExceptionFromTheLoaderStillReachesTheCaller() {
        Callable<String> failingLoader = () -> {
            throw new IllegalArgumentException("db down");
        };

        assertThatThrownBy(() -> cache.get("k", failingLoader)).isInstanceOf(Cache.ValueRetrievalException.class);

        assertThat(sink.last().errorType()).isNotNull();
    }

    // ---- capture must never break the cache ----

    @Test
    void aBrokenSinkDoesNotAffectTheCacheCall() {
        CacheEventSink broken = (event, nanos) -> {
            throw new IllegalStateException("sink down");
        };
        CacheCaptureRecorder fragile = new CacheCaptureRecorder("shop", null, CacheKeyMode.FULL, 120, List.of(broken));
        KraftPulseCache wrapped = new KraftPulseCache(underlying, () -> fragile);

        wrapped.put("k", "v");

        assertThat(wrapped.get("k").get()).isEqualTo("v");
    }

    @Test
    void aRecorderThatIsNotReadyYetIsSkipped() {
        KraftPulseCache early = new KraftPulseCache(underlying, () -> null);

        early.put("k", "v");

        assertThat(early.get("k").get()).isEqualTo("v");
        assertThat(sink.events).isEmpty();
    }

    @Test
    void aRecorderSupplierThatThrowsIsIgnored() {
        KraftPulseCache fragile = new KraftPulseCache(underlying, () -> {
            throw new IllegalStateException("context closing");
        });

        fragile.put("k", "v");

        assertThat(fragile.get("k").get()).isEqualTo("v");
    }

    // ---- asynchronous (reactive) caches ----

    @Test
    void asynchronousRetrievalRecordsMissThenHit() {
        KraftPulseCache async = new KraftPulseCache(new AsyncStubCache(), () -> recorder);

        assertThat(async.retrieve("k").join()).isNull();
        async.put("k", "v");
        assertThat(async.retrieve("k").join()).isEqualTo("v");

        assertThat(sink.events).extracting(ApplicationCacheEvent::action).containsExactly("GET", "PUT", "GET");
        assertThat(sink.events).extracting(ApplicationCacheEvent::isHit).containsExactly(false, false, true);
    }

    @Test
    void asynchronousRetrievalWithALoaderRecordsMissThenHit() {
        KraftPulseCache async = new KraftPulseCache(new AsyncStubCache(), () -> recorder);
        AtomicBoolean loaderRan = new AtomicBoolean();
        Supplier<CompletableFuture<String>> loader = () -> {
            loaderRan.set(true);
            return CompletableFuture.completedFuture("loaded");
        };

        assertThat(async.retrieve("k", loader).join()).isEqualTo("loaded");
        assertThat(loaderRan).isTrue();
        loaderRan.set(false);
        assertThat(async.retrieve("k", loader).join()).isEqualTo("loaded");
        assertThat(loaderRan).isFalse();

        assertThat(sink.events).extracting(ApplicationCacheEvent::isHit).containsExactly(false, true);
        assertThat(sink.events.get(0).missCount()).isEqualTo(1);
        assertThat(sink.events.get(1).hitCount()).isEqualTo(1);
    }

    @Test
    void anAsynchronousFailureIsRecordedAsAnError() {
        Cache failing = new AsyncStubCache() {
            @Override
            public CompletableFuture<?> retrieve(Object key) {
                return CompletableFuture.failedFuture(new IllegalStateException("redis timeout"));
            }
        };
        KraftPulseCache async = new KraftPulseCache(failing, () -> recorder);

        assertThatThrownBy(() -> async.retrieve("k").join()).hasRootCauseMessage("redis timeout");

        assertThat(sink.last().errorType()).isEqualTo("java.lang.IllegalStateException");
        assertThat(sink.last().errorMessage()).isEqualTo("redis timeout");
    }

    // ---- test doubles ----

    private static final class BrokenCache extends ConcurrentMapCache {
        BrokenCache() {
            super("broken");
        }

        @Override
        protected Object lookup(Object key) {
            throw new IllegalStateException("redis down");
        }
    }

    /** A minimal Cache that supports CompletableFuture retrieval, like Caffeine's async mode. */
    private static class AsyncStubCache implements Cache {
        private final Map<Object, Object> store = new ConcurrentHashMap<>();

        @Override
        public String getName() {
            return "async";
        }

        @Override
        public Object getNativeCache() {
            return store;
        }

        @Override
        public ValueWrapper get(Object key) {
            Object value = store.get(key);
            return value == null ? null : new SimpleValueWrapper(value);
        }

        @Override
        public <T> T get(Object key, Class<T> type) {
            return type.cast(store.get(key));
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T get(Object key, Callable<T> loader) {
            Object value = store.get(key);
            if (value == null) {
                try {
                    value = loader.call();
                } catch (Exception e) {
                    throw new ValueRetrievalException(key, loader, e);
                }
                store.put(key, value);
            }
            return (T) value;
        }

        @Override
        public void put(Object key, Object value) {
            store.put(key, value);
        }

        @Override
        public void evict(Object key) {
            store.remove(key);
        }

        @Override
        public void clear() {
            store.clear();
        }

        @Override
        public CompletableFuture<?> retrieve(Object key) {
            return CompletableFuture.completedFuture(store.get(key));
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> CompletableFuture<T> retrieve(Object key, Supplier<CompletableFuture<T>> loader) {
            Object existing = store.get(key);
            if (existing != null) {
                return CompletableFuture.completedFuture((T) existing);
            }
            return loader.get().thenApply(value -> {
                store.put(key, value);
                return value;
            });
        }
    }
}