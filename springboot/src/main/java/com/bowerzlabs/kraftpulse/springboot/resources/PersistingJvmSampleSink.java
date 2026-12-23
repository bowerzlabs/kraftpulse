package com.bowerzlabs.kraftpulse.springboot.resources;

import com.bowerzlabs.kraftpulse.shared.model.JvmSample;
import com.bowerzlabs.kraftpulse.shared.store.JvmSampleRepository;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Duration;
import java.time.Instant;

/**
 * Writes each sample to the JVM sample repository and prunes old rows about once an hour.
 * Does nothing when no repository exists (for example a non-SQLite default store).
 */
public final class PersistingJvmSampleSink implements JvmSampleSink {

    private static final Duration PRUNE_EVERY = Duration.ofHours(1);

    private final ObjectProvider<JvmSampleRepository> repository;
    private final Duration retention;
    private volatile Instant lastPrune = Instant.EPOCH;

    public PersistingJvmSampleSink(ObjectProvider<JvmSampleRepository> repository, Duration retention) {
        this.repository = repository;
        this.retention = retention;
    }

    @Override
    public void accept(JvmSample sample) {
        JvmSampleRepository repo = repository.getIfAvailable();
        if (repo == null) {
            return;
        }
        repo.save(sample);

        Instant now = sample.timestamp();
        if (Duration.between(lastPrune, now).compareTo(PRUNE_EVERY) >= 0) {
            lastPrune = now;
            repo.deleteOlderThan(now.minus(retention));
        }
    }
}