package com.bowerzlabs.kraftpulse.springboot.web.jvm;

import com.bowerzlabs.kraftpulse.shared.model.JvmBucket;
import com.bowerzlabs.kraftpulse.shared.model.JvmSample;
import com.bowerzlabs.kraftpulse.shared.store.JvmSampleRepository;
import com.bowerzlabs.kraftpulse.springboot.resources.InMemoryJvmSampleBuffer;
import com.bowerzlabs.kraftpulse.springboot.resources.JvmBuckets;
import com.bowerzlabs.kraftpulse.springboot.resources.JvmMetricsReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** JVM-wide numbers. They are not per module: the JVM is one process shared by all modules. */
@RestController
@RequestMapping("/kraft/pulse/api/jvm")
public class KraftPulseJvmController {

    private static final Logger LOG = LoggerFactory.getLogger(KraftPulseJvmController.class);

    /** Same ranges as the dashboard. */
    private static final Map<String, Duration> RANGES = Map.of(
            "1h", Duration.ofHours(1),
            "6h", Duration.ofHours(6),
            "24h", Duration.ofHours(24),
            "7d", Duration.ofDays(7),
            "14d", Duration.ofDays(14),
            "30d", Duration.ofDays(30));

    /** About this many points per chart, whatever the range. */
    private static final int TARGET_POINTS = 120;

    public record JvmMetricsResponse(Instant from, Instant to, int bucketSeconds,
                                     JvmSample latest, List<JvmBucket> buckets) {
    }

    private final ObjectProvider<JvmSampleRepository> repository;
    private final ObjectProvider<InMemoryJvmSampleBuffer> buffer;
    private final ObjectProvider<JvmMetricsReader> reader;

    public KraftPulseJvmController(ObjectProvider<JvmSampleRepository> repository,
                                   ObjectProvider<InMemoryJvmSampleBuffer> buffer,
                                   ObjectProvider<JvmMetricsReader> reader) {
        this.repository = repository;
        this.buffer = buffer;
        this.reader = reader;
    }

    /** What the dashboard's Resources card shows: a live reading plus bucketed history for the range. */
    @GetMapping("/metrics")
    public JvmMetricsResponse metrics(@RequestParam(defaultValue = "6h") String range) {
        Duration window = RANGES.get(range);
        if (window == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown range: " + range);
        }
        Instant to = Instant.now();
        Instant from = to.minus(window);
        int bucketSeconds = (int) Math.max(15, window.toSeconds() / TARGET_POINTS);

        JvmMetricsReader live = reader.getIfAvailable();
        return new JvmMetricsResponse(from, to, bucketSeconds,
                live != null ? live.sample() : null,
                buckets(from, to, bucketSeconds));
    }

    /** Raw recent samples from memory, for debugging. */
    @GetMapping("/samples")
    public List<JvmSample> samples(@RequestParam(defaultValue = "60") int minutes) {
        InMemoryJvmSampleBuffer b = buffer.getIfAvailable();
        if (b == null) {
            return List.of();
        }
        int clamped = Math.max(1, Math.min(minutes, 24 * 60));
        return b.since(Instant.now().minus(Duration.ofMinutes(clamped)));
    }

    /** From the database when there is one, otherwise (or if it fails) from the in-memory buffer. */
    private List<JvmBucket> buckets(Instant from, Instant to, int bucketSeconds) {
        JvmSampleRepository repo = repository.getIfAvailable();
        if (repo != null) {
            try {
                return repo.buckets(from, to, bucketSeconds);
            } catch (Exception e) {
                LOG.debug("KraftPulse could not read JVM samples from storage, using memory", e);
            }
        }
        InMemoryJvmSampleBuffer b = buffer.getIfAvailable();
        return b == null ? List.of() : JvmBuckets.of(b.since(from), bucketSeconds);
    }
}