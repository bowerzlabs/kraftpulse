package com.bowerzlabs.kraftpulse.springboot.cache;

import java.util.Locale;

/**
 * Works out which cache provider is behind a Spring Cache from class names alone, so KraftPulse
 * needs no compile-time dependency on Redis, Caffeine, Ehcache and the rest.
 */
public final class CacheSystems {

    public static final String REDIS = "REDIS";
    public static final String CAFFEINE = "CAFFEINE";
    public static final String EHCACHE = "EHCACHE";
    public static final String HAZELCAST = "HAZELCAST";
    public static final String INFINISPAN = "INFINISPAN";
    public static final String MEMCACHED = "MEMCACHED";
    public static final String JCACHE = "JCACHE";
    public static final String CONCURRENT_MAP = "CONCURRENT_MAP";
    public static final String NOOP = "NOOP";
    public static final String OTHER = "OTHER";

    private CacheSystems() {
    }

    /**
     * @param cacheClassName  class of the Spring Cache, e.g. org.springframework.data.redis.cache.RedisCache
     * @param nativeClassName class of getNativeCache(), e.g. a Caffeine or JSR-107 implementation
     */
    public static String detect(String cacheClassName, String nativeClassName) {
        String names = ((cacheClassName == null ? "" : cacheClassName) + " "
                + (nativeClassName == null ? "" : nativeClassName)).toLowerCase(Locale.ROOT);

        // Specific providers first: Ehcache and others are often reached through the generic JCache adapter.
        if (names.contains("redis")) return REDIS; // also Redisson and Lettuce-backed caches
        if (names.contains("caffeine")) return CAFFEINE;
        if (names.contains("ehcache")) return EHCACHE;
        if (names.contains("hazelcast")) return HAZELCAST;
        if (names.contains("infinispan")) return INFINISPAN;
        if (names.contains("memcache")) return MEMCACHED;
        if (names.contains("jcache") || names.contains("javax.cache") || names.contains("jakarta.cache")) return JCACHE;
        if (names.contains("concurrentmap")) return CONCURRENT_MAP;
        if (names.contains("noopcache")) return NOOP;
        return OTHER;
    }
}