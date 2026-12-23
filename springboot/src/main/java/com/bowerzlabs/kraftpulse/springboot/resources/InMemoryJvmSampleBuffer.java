package com.bowerzlabs.kraftpulse.springboot.resources;

import com.bowerzlabs.kraftpulse.shared.model.JvmSample;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Keeps the most recent samples in memory. Lost on restart; a store-backed sink can persist them. */
public final class InMemoryJvmSampleBuffer implements JvmSampleSink {

    private final int capacity;
    private final ArrayDeque<JvmSample> samples;

    public InMemoryJvmSampleBuffer(int capacity) {
        this.capacity = Math.max(1, capacity);
        this.samples = new ArrayDeque<>(this.capacity);
    }

    @Override
    public synchronized void accept(JvmSample sample) {
        if (samples.size() >= capacity) {
            samples.pollFirst();
        }
        samples.addLast(sample);
    }

    /** Samples taken at or after {@code from}, oldest first. */
    public synchronized List<JvmSample> since(Instant from) {
        List<JvmSample> out = new ArrayList<>();
        for (JvmSample s : samples) {
            if (!s.timestamp().isBefore(from)) {
                out.add(s);
            }
        }
        return out;
    }
}