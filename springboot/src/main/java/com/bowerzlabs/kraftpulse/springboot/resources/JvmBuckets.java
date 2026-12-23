package com.bowerzlabs.kraftpulse.springboot.resources;

import com.bowerzlabs.kraftpulse.shared.model.JvmBucket;
import com.bowerzlabs.kraftpulse.shared.model.JvmSample;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/** Buckets in-memory samples the same way the database does, for when nothing is persisted. */
public final class JvmBuckets {

    private JvmBuckets() {
    }

    /** @param samples oldest first */
    public static List<JvmBucket> of(List<JvmSample> samples, int bucketSeconds) {
        int size = Math.max(1, bucketSeconds);
        Map<Long, List<JvmSample>> groups = new TreeMap<>();
        for (JvmSample s : samples) {
            groups.computeIfAbsent(s.timestamp().getEpochSecond() / size, k -> new ArrayList<>()).add(s);
        }

        List<JvmBucket> out = new ArrayList<>();
        groups.forEach((key, g) -> {
            JvmSample first = g.get(0);
            JvmSample last = g.get(g.size() - 1);
            out.add(new JvmBucket(
                    Instant.ofEpochSecond(key * size),
                    (long) g.stream().mapToLong(JvmSample::heapUsedBytes).average().orElse(0),
                    g.stream().mapToLong(JvmSample::heapUsedBytes).max().orElse(0),
                    g.stream().mapToLong(JvmSample::heapCommittedBytes).max().orElse(0),
                    g.stream().mapToLong(JvmSample::heapMaxBytes).max().orElse(0),
                    g.stream().map(JvmSample::rssBytes).filter(v -> v != null).max(Long::compare).orElse(null),
                    average(g, JvmSample::processCpu),
                    average(g, JvmSample::systemCpu),
                    g.stream().mapToInt(JvmSample::threadsLive).max().orElse(0),
                    Math.max(0, last.gcCount() - first.gcCount()),
                    Math.max(0, last.gcTimeMs() - first.gcTimeMs())));
        });
        return out;
    }

    private static Double average(List<JvmSample> g, Function<JvmSample, Double> field) {
        return g.stream().map(field).filter(v -> v != null).mapToDouble(Double::doubleValue).average().stream()
                .boxed().findFirst().orElse(null);
    }
}