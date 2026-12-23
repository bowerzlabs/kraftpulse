package com.bowerzlabs.kraftpulse.springboot.resources;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

/**
 * Measures what one request cost on its own thread. Micrometer and OTel only report JVM-wide
 * numbers, so thread-level allocation and CPU come from the JDK's per-thread counters.
 *
 * <ul>
 *   <li><b>allocatedBytes / cpuTimeNanos</b>: exact for the request thread. Work handed to other
 *       threads (@Async, executors) is not counted, and virtual threads report null.</li>
 *   <li><b>gcCount / gcTimeMs</b>: JVM-wide during the request. They show that a GC overlapped the
 *       request, not that the request caused it.</li>
 *   <li><b>heapUsedBytes</b>: heap in use at the end, as context only. It is shared with every
 *       other request, so it is not this request's footprint.</li>
 * </ul>
 */
public final class RequestResourceProbe {

    /** Counters at the start of the request. */
    public record Start(Long allocatedBytes, Long cpuTimeNanos, long gcCount, long gcTimeMs) {
    }

    /** What the request used, stored on the request event. Nullable fields were unavailable. */
    public record Usage(Long allocatedBytes, Long cpuTimeNanos, long heapUsedBytes, long gcCount, long gcTimeMs) {
    }

    /**
     * Thread.isVirtual() only exists on JDK 21+. Looking it up at runtime keeps this class compiling
     * at any language level; where the method is missing there are no virtual threads anyway.
     */
    private static final MethodHandle IS_VIRTUAL = lookupIsVirtual();

    private static MethodHandle lookupIsVirtual() {
        try {
            return MethodHandles.publicLookup()
                    .findVirtual(Thread.class, "isVirtual", MethodType.methodType(boolean.class));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static boolean isVirtual(Thread thread) {
        if (IS_VIRTUAL == null) {
            return false;
        }
        try {
            return (boolean) IS_VIRTUAL.invokeExact(thread);
        } catch (Throwable e) {
            return false;
        }
    }

    private final JvmMetricsReader jvm;
    private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private final com.sun.management.ThreadMXBean sunThreads;
    private final boolean cpuSupported;

    public RequestResourceProbe(JvmMetricsReader jvm) {
        this.jvm = jvm;
        this.sunThreads = threads instanceof com.sun.management.ThreadMXBean sun
                && sun.isThreadAllocatedMemorySupported()
                && sun.isThreadAllocatedMemoryEnabled() ? sun : null;
        this.cpuSupported = threads.isCurrentThreadCpuTimeSupported() && threads.isThreadCpuTimeEnabled();
    }

    public Start begin() {
        boolean platform = !isVirtual(Thread.currentThread());
        return new Start(
                platform ? allocated() : null,
                platform ? cpu() : null,
                jvm.gcCount(),
                jvm.gcTimeMs());
    }

    public Usage end(Start start) {
        boolean platform = !isVirtual(Thread.currentThread());
        return new Usage(
                delta(platform ? allocated() : null, start.allocatedBytes()),
                delta(platform ? cpu() : null, start.cpuTimeNanos()),
                jvm.heapUsed(),
                Math.max(0, jvm.gcCount() - start.gcCount()),
                Math.max(0, jvm.gcTimeMs() - start.gcTimeMs()));
    }

    private Long allocated() {
        if (sunThreads == null) {
            return null;
        }
        long v = sunThreads.getCurrentThreadAllocatedBytes();
        return v < 0 ? null : v;
    }

    private Long cpu() {
        if (!cpuSupported) {
            return null;
        }
        long v = threads.getCurrentThreadCpuTime();
        return v < 0 ? null : v;
    }

    private static Long delta(Long end, Long start) {
        return end == null || start == null ? null : Math.max(0, end - start);
    }
}