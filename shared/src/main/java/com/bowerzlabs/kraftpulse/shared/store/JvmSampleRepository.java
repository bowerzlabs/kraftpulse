package com.bowerzlabs.kraftpulse.shared.store;

import com.bowerzlabs.kraftpulse.shared.model.JvmBucket;
import com.bowerzlabs.kraftpulse.shared.model.JvmSample;

import java.time.Instant;
import java.util.List;

/**
 * Persistence for JVM-wide samples. Kept apart from {@link KraftPulseEventStore} because the JVM
 * is one process shared by every module, so samples live in the default store only.
 */
public interface JvmSampleRepository {

    void save(JvmSample sample);

    /** Samples between {@code from} and {@code to}, folded into buckets of {@code bucketSeconds}, oldest first. */
    List<JvmBucket> buckets(Instant from, Instant to, int bucketSeconds);

    /** Deletes samples older than {@code cutoff} and returns how many were removed. */
    int deleteOlderThan(Instant cutoff);
}