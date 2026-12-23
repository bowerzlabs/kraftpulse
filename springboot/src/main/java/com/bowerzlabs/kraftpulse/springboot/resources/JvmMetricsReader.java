package com.bowerzlabs.kraftpulse.springboot.resources;

import com.bowerzlabs.kraftpulse.shared.model.JvmSample;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.binder.jvm.ClassLoaderMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmGcMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmMemoryMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmThreadMetrics;
import io.micrometer.core.instrument.binder.system.FileDescriptorMetrics;
import io.micrometer.core.instrument.binder.system.ProcessorMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Reads JVM metrics through Micrometer's standard binders (the same ones Spring Boot Actuator
 * uses). It owns a private registry, so it works without Actuator, never changes the host
 * application's own metrics, and does not depend on how the host configured Micrometer.
 */
public final class JvmMetricsReader implements AutoCloseable {

    private static final Path PROC_STATUS = Path.of("/proc/self/status");

    private final MeterRegistry registry = new SimpleMeterRegistry();
    private final JvmGcMetrics gcMetrics = new JvmGcMetrics();
    private final boolean rssSupported = Files.isReadable(PROC_STATUS);

    private final List<Gauge> heapUsed;
    private final List<Gauge> heapCommitted;
    private final List<Gauge> heapMax;
    private final List<Gauge> nonHeapUsed;
    private final Gauge threadsLive;
    private final Gauge threadsPeak;
    private final Gauge processCpu;
    private final Gauge systemCpu;
    private final Gauge openFiles;
    private final Gauge classesLoaded;

    public JvmMetricsReader() {
        new JvmMemoryMetrics().bindTo(registry);
        gcMetrics.bindTo(registry);
        new JvmThreadMetrics().bindTo(registry);
        new ClassLoaderMetrics().bindTo(registry);
        new ProcessorMetrics().bindTo(registry);
        new FileDescriptorMetrics().bindTo(registry);

        // Memory pools are fixed at startup, so look the gauges up once.
        heapUsed = pools("jvm.memory.used", "heap");
        heapCommitted = pools("jvm.memory.committed", "heap");
        heapMax = pools("jvm.memory.max", "heap");
        nonHeapUsed = pools("jvm.memory.used", "nonheap");
        threadsLive = registry.find("jvm.threads.live").gauge();
        threadsPeak = registry.find("jvm.threads.peak").gauge();
        processCpu = registry.find("process.cpu.usage").gauge();
        systemCpu = registry.find("system.cpu.usage").gauge();
        openFiles = registry.find("process.files.open").gauge();
        classesLoaded = registry.find("jvm.classes.loaded").gauge();
    }

    public long heapUsed() {
        return sum(heapUsed);
    }

    /** Total GC pauses so far. Pause timers are created on the first GC, so look them up each time. */
    public long gcCount() {
        long count = 0;
        for (Timer t : registry.find("jvm.gc.pause").timers()) {
            count += t.count();
        }
        return count;
    }

    public long gcTimeMs() {
        double ms = 0;
        for (Timer t : registry.find("jvm.gc.pause").timers()) {
            ms += t.totalTime(TimeUnit.MILLISECONDS);
        }
        return (long) ms;
    }

    public JvmSample sample() {
        return new JvmSample(
                Instant.now(),
                sum(heapUsed),
                sum(heapCommitted),
                sum(heapMax),
                sum(nonHeapUsed),
                gcCount(),
                gcTimeMs(),
                (int) whole(threadsLive, 0),
                (int) whole(threadsPeak, 0),
                fraction(processCpu),
                fraction(systemCpu),
                nullableWhole(openFiles),
                nullableWhole(classesLoaded),
                rssBytes()
        );
    }

    /** Pool maxima of -1 (undefined) and NaN are skipped, so summing gives the heap total. */
    private static long sum(Collection<Gauge> gauges) {
        double total = 0;
        for (Gauge g : gauges) {
            double v = g.value();
            if (!Double.isNaN(v) && v > 0) {
                total += v;
            }
        }
        return (long) total;
    }

    private List<Gauge> pools(String name, String area) {
        return List.copyOf(registry.find(name).tag("area", area).gauges());
    }

    private static Double fraction(Gauge g) {
        if (g == null) {
            return null;
        }
        double v = g.value();
        return Double.isNaN(v) || v < 0 ? null : v;
    }

    private static Long nullableWhole(Gauge g) {
        if (g == null) {
            return null;
        }
        double v = g.value();
        return Double.isNaN(v) || v < 0 ? null : (long) v;
    }

    private static long whole(Gauge g, long fallback) {
        Long v = nullableWhole(g);
        return v != null ? v : fallback;
    }

    private Long rssBytes() {
        if (!rssSupported) {
            return null;
        }
        try (Stream<String> lines = Files.lines(PROC_STATUS)) {
            return lines.filter(l -> l.startsWith("VmRSS:"))
                    .findFirst()
                    .map(l -> Long.parseLong(l.replaceAll("[^0-9]", "")) * 1024)
                    .orElse(null);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public void close() {
        gcMetrics.close();
        registry.close();
    }
}