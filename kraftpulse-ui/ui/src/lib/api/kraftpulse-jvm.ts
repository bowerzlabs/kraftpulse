import { apiFetch } from './client'
import type { RangeKey } from './kraftpulse'

/** One live reading of the whole JVM. Mirrors JvmSample. Nullable fields are not reported on every platform. */
export interface JvmSample {
    timestamp: string
    heapUsedBytes: number
    heapCommittedBytes: number
    heapMaxBytes: number
    nonHeapUsedBytes: number
    /** Cumulative since JVM start. */
    gcCount: number
    gcTimeMs: number
    threadsLive: number
    threadsPeak: number
    /** 0..1 */
    processCpu: number | null
    systemCpu: number | null
    openFiles: number | null
    classesLoaded: number | null
    /** Resident set size: the RAM the process really holds (Linux only). */
    rssBytes: number | null
}

/** Samples folded into one chart point. Mirrors JvmBucket. */
export interface JvmBucket {
    ts: string
    heapUsedAvg: number
    heapUsedMax: number
    heapCommittedMax: number
    heapMaxBytes: number
    rssMax: number | null
    processCpuAvg: number | null
    systemCpuAvg: number | null
    threadsLiveMax: number
    /** GC pauses inside this bucket. */
    gcCountDelta: number
    gcTimeMsDelta: number
}

export interface JvmMetrics {
    from: string
    to: string
    bucketSeconds: number
    latest: JvmSample | null
    buckets: JvmBucket[]
}

export const getJvmMetrics = (range: RangeKey) =>
    apiFetch<JvmMetrics>(`/jvm/metrics?range=${range}`)