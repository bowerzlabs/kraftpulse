package com.bowerzlabs.kraftpulse.springboot.resources;

import com.bowerzlabs.kraftpulse.shared.model.JvmSample;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Takes a JVM sample on a fixed interval and hands it to every sink. It runs on its own daemon
 * thread rather than @Scheduled, so it needs no scheduling setup in the host app and is never
 * captured as one of the application's own jobs.
 */
public final class KraftPulseJvmSampler implements InitializingBean, DisposableBean {

    private static final Logger LOG = LoggerFactory.getLogger(KraftPulseJvmSampler.class);

    private final JvmMetricsReader reader;
    private final List<JvmSampleSink> sinks;
    private final Duration interval;
    private ScheduledExecutorService executor;

    public KraftPulseJvmSampler(JvmMetricsReader reader, List<JvmSampleSink> sinks, Duration interval) {
        this.reader = reader;
        this.sinks = List.copyOf(sinks);
        this.interval = interval;
    }

    @Override
    public void afterPropertiesSet() {
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "kraftpulse-jvm-sampler");
            t.setDaemon(true);
            return t;
        });
        long periodMs = Math.max(1000, interval.toMillis());
        executor.scheduleAtFixedRate(this::tick, 1000, periodMs, TimeUnit.MILLISECONDS);
        LOG.info("KraftPulse JVM sampling every {} ms", periodMs);
    }

    private void tick() {
        try {
            JvmSample sample = reader.sample();
            for (JvmSampleSink sink : sinks) {
                try {
                    sink.accept(sample);
                } catch (Exception e) {
                    LOG.debug("KraftPulse JVM sample sink failed", e);
                }
            }
        } catch (Exception e) {
            // Observability must never break the host application, and a failed tick must not stop the schedule.
            LOG.debug("KraftPulse could not take a JVM sample", e);
        }
    }

    @Override
    public void destroy() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}