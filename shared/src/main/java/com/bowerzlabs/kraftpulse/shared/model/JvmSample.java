package com.bowerzlabs.kraftpulse.shared.model;

import java.time.Instant;

/**
 * One reading of JVM-wide resource usage. The JVM is a single process shared by every module, so
 * samples are not tied to a module. GC figures are cumulative since JVM start: subtract two
 * samples to get a rate. Nullable fields are unavailable on some platforms.
 */
public record JvmSample(
        Instant timestamp,
        long heapUsedBytes,
        long heapCommittedBytes,
        long heapMaxBytes,
        long nonHeapUsedBytes,
        long gcCount,
        long gcTimeMs,
        int threadsLive,
        int threadsPeak,
        /** Fraction 0..1 of one machine's CPU used by this JVM. */
        Double processCpu,
        /** Fraction 0..1 of the whole machine's (or container's) CPU in use. */
        Double systemCpu,
        Long openFiles,
        Long classesLoaded,
        /** Resident set size from /proc (Linux only): the real RAM held by the process. */
        Long rssBytes
) {
}