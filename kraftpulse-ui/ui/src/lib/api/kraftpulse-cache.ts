import { apiFetch } from './client'

/** Counters for one cache since the application started. Mirrors InMemoryCacheEventBuffer.CacheStats. */
export interface CacheStats {
    /** REDIS, CAFFEINE, EHCACHE, HAZELCAST, JCACHE, CONCURRENT_MAP, ... */
    cacheSystem: string
    cacheName: string
    calls: number
    hits: number
    misses: number
    /** hits / (hits + misses), 0 when there were no lookups. */
    hitRatio: number
    puts: number
    /** Includes clear and invalidate. */
    evictions: number
    errors: number
    avgMicros: number
}

/** One cache operation. Mirrors ApplicationCacheEvent. */
export interface CacheEvent {
    id: string
    traceId: string
    spanId: string
    applicationName: string
    cacheSystem: string
    cacheName: string
    /** GET, BULK_GET, PUT, PUT_IF_ABSENT, EVICT, CLEAR, INVALIDATE */
    action: string
    /** Sanitised per kraftpulse.cache.key-mode; "*" for operations on the whole cache. */
    key: string
    hitCount: number
    missCount: number
    /** Whole milliseconds, so 0 for most in-memory caches. */
    durationMs: number
    /** -1 when unknown. */
    sizeBytes: number
    errorType: string | null
    errorMessage: string | null
    timestamp: string
}

export const getCacheStats = () => apiFetch<CacheStats[]>('/cache/stats')

export const getCacheEvents = (limit = 10) => apiFetch<CacheEvent[]>(`/cache/events?limit=${limit}`)