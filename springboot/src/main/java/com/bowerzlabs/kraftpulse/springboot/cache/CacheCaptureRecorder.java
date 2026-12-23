package com.bowerzlabs.kraftpulse.springboot.cache;

import com.bowerzlabs.kraftpulse.core.trace.TraceContext;
import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
import com.bowerzlabs.kraftpulse.shared.model.ApplicationCacheEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Turns one cache operation into an {@link ApplicationCacheEvent} and hands it to the sinks. */
public final class CacheCaptureRecorder {

    private static final Logger LOG = LoggerFactory.getLogger(CacheCaptureRecorder.class);
    private static final int MAX_ERROR_LENGTH = 500;

    private final String applicationName;
    private final TraceProvider traceProvider; // nullable
    private final CacheKeyMode keyMode;
    private final int maxKeyLength;
    private final List<CacheEventSink> sinks;

    public CacheCaptureRecorder(String applicationName, TraceProvider traceProvider, CacheKeyMode keyMode,
                                int maxKeyLength, List<CacheEventSink> sinks) {
        this.applicationName = applicationName;
        this.traceProvider = traceProvider;
        this.keyMode = keyMode;
        this.maxKeyLength = Math.max(1, maxKeyLength);
        this.sinks = List.copyOf(sinks);
    }

    /** Never throws: observability must not break the host application. */
    public void record(String cacheSystem, String cacheName, String action, Object key,
                       long hits, long misses, long durationNanos, long sizeBytes, Throwable error) {
        try {
            String[] ids = ids();
            ApplicationCacheEvent event = new ApplicationCacheEvent(
                    UUID.randomUUID().toString(),
                    ids[0],
                    ids[1],
                    applicationName,
                    cacheSystem,
                    cacheName,
                    action,
                    formatKey(key),
                    hits,
                    misses,
                    TimeUnit.NANOSECONDS.toMillis(durationNanos),
                    sizeBytes,
                    hits > 0,
                    error == null ? null : error.getClass().getName(),
                    error == null ? null : truncate(error.getMessage(), MAX_ERROR_LENGTH),
                    Instant.now());

            for (CacheEventSink sink : sinks) {
                try {
                    sink.accept(event, durationNanos);
                } catch (Exception e) {
                    LOG.debug("KraftPulse cache event sink failed", e);
                }
            }
        } catch (Exception e) {
            LOG.debug("KraftPulse could not record a cache event", e);
        }
    }

    public String formatKey(Object key) {
        if (key == null || keyMode == CacheKeyMode.NONE) {
            return "*";
        }
        String text;
        try {
            text = String.valueOf(key);
        } catch (RuntimeException e) { // a key whose toString() throws
            text = key.getClass().getName();
        }
        return keyMode == CacheKeyMode.HASH ? hash(text) : truncate(text, maxKeyLength);
    }

    /** The active trace when there is one, otherwise fresh ids so the event is still well formed. */
    private String[] ids() {
        TraceContext context = null;
        if (traceProvider != null) {
            try {
                context = traceProvider.currentContext();
            } catch (RuntimeException ignored) {
                // fall through to generated ids
            }
        }
        String traceId = context != null && notBlank(context.traceId()) ? context.traceId() : randomHex(32);
        String spanId = context != null && notBlank(context.spanId()) ? context.spanId() : randomHex(16);
        return new String[]{traceId, spanId};
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String randomHex(int length) {
        return UUID.randomUUID().toString().replace("-", "").substring(0, length);
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    private static String hash(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 12);
        } catch (NoSuchAlgorithmException e) { // every JVM ships SHA-256
            throw new IllegalStateException(e);
        }
    }
}