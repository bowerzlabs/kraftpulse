package com.bowerzlabs.kraftpulse.shared.model;

import java.time.Instant;

/**
 * JVM samples folded into one time bucket for charting. Long ranges are bucketed in the
 * database so the dashboard never has to load every raw sample.
 */
public record JvmBucket(
        /** Start of the bucket. */
        Instant ts,
        long heapUsedAvg,
        long heapUsedMax,
        long heapCommittedMax,
        long heapMaxBytes,
        /** Largest resident set size in the bucket; null when the platform does not report it. */
        Long rssMax,
        Double processCpuAvg,
        Double systemCpuAvg,
        int threadsLiveMax,
        /** GC pauses that happened inside this bucket. */
        long gcCountDelta,
        long gcTimeMsDelta
) {
}