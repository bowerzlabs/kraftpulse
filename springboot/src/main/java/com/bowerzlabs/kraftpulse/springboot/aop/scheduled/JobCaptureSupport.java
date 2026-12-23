package com.bowerzlabs.kraftpulse.springboot.aop.scheduled;

import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
import com.bowerzlabs.kraftpulse.core.trace.OtelTraceProvider;
import com.bowerzlabs.kraftpulse.core.trace.TraceContext;
import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
import com.bowerzlabs.kraftpulse.shared.model.ApplicationExceptionEvent;
import com.bowerzlabs.kraftpulse.shared.model.ApplicationJobScheduledJobEvent;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.util.StringUtils;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared capture logic for every kind of job (scheduled, async, runners, @TrackedJob).
 * The job kind is stored in the event's executionType: CRON, FIXED_RATE, FIXED_DELAY,
 * ASYNC, APPLICATION_RUNNER, COMMAND_LINE_RUNNER, or whatever @TrackedJob(type=...) says.
 */
public class JobCaptureSupport {

    private final KraftPulseCaptureService captureService;
    private final TraceProvider traceProvider;
    private final String applicationName;
    private final ConcurrentHashMap<String, Instant> lastSuccessByJob = new ConcurrentHashMap<>();

    public JobCaptureSupport(KraftPulseCaptureService captureService, TraceProvider traceProvider, String applicationName) {
        this.captureService = Objects.requireNonNull(captureService, "captureService must not be null");
        this.traceProvider = Objects.requireNonNull(traceProvider, "traceProvider must not be null");
        this.applicationName = applicationName;
    }

    /** Derives job name/group from the target class and method. */
    public Object capture(ProceedingJoinPoint pjp, String traceKind, String executionType, String expression) throws Throwable {
        Method method = resolveTargetMethod(pjp);
        Class<?> targetClass = pjp.getTarget() != null ? AopUtils.getTargetClass(pjp.getTarget()) : method.getDeclaringClass();
        return capture(pjp, traceKind, displayName(targetClass) + "#" + method.getName(),
                targetClass.getPackageName(), executionType, expression);
    }

    public Object capture(ProceedingJoinPoint pjp, String traceKind, String jobName, String jobGroup,
                          String executionType, String expression) throws Throwable {
        String id = UUID.randomUUID().toString();
        String threadName = Thread.currentThread().getName();

        TraceContext existingContext = traceProvider.currentContext();
        String existingRequestId = existingContext != null && StringUtils.hasText(existingContext.requestId())
                ? existingContext.requestId() : null;

        if (existingRequestId != null && traceProvider instanceof OtelTraceProvider otelProvider) {
            otelProvider.setRequestIdentifier(existingRequestId);
        }

        TraceContext started = traceProvider.startTrace(traceKind + ":" + jobName);
        String requestId = started != null && StringUtils.hasText(started.requestId()) ? started.requestId() : existingRequestId;
        String traceId = started != null && StringUtils.hasText(started.traceId())
                ? started.traceId() : UUID.randomUUID().toString().replace("-", "");
        String spanId = started != null && StringUtils.hasText(started.spanId())
                ? started.spanId() : UUID.randomUUID().toString().replace("-", "").substring(0, 16);

        long startNanos = System.nanoTime();
        try {
            Object result = pjp.proceed();
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            Instant previousSuccess = lastSuccessByJob.put(jobName, Instant.now());
            emitSafely(ApplicationJobScheduledJobEvent.success(id, requestId, traceId, spanId, applicationName,
                    jobName, jobGroup, expression, executionType, threadName, durationMs, previousSuccess));
            return result;
        } catch (Throwable ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            emitSafely(ApplicationJobScheduledJobEvent.failure(id, requestId, traceId, spanId, applicationName,
                    jobName, jobGroup, expression, executionType, threadName, durationMs, ex));
            emitExceptionSafely(JobExceptionEvents.from(ex, requestId, traceId, spanId, applicationName, jobName));
            throw ex;
        } finally {
            traceProvider.endTrace(started);
        }
    }

    private void emitSafely(ApplicationJobScheduledJobEvent event) {
        try {
            captureService.captureScheduledJob(event);
        } catch (Exception ignored) {
            // Never fail a job because of a telemetry sink error
        }
    }

    private void emitExceptionSafely(ApplicationExceptionEvent event) {
        try {
            // ASSUMPTION: adjust to your capture service's exception method if it is named differently
            captureService.captureException(event);
        } catch (Exception ignored) {
            // Never mask the job's own exception with a telemetry failure
        }
    }

    private static Method resolveTargetMethod(ProceedingJoinPoint pjp) {
        Method method = ((MethodSignature) pjp.getSignature()).getMethod();
        Object target = pjp.getTarget();
        // getMostSpecificMethod also works for package-private / protected methods
        return target == null ? method : AopUtils.getMostSpecificMethod(method, AopUtils.getTargetClass(target));
    }

    /** Lambda runners have names like AppConfig$$Lambda/0x123; keep just "AppConfig". */
    private static String displayName(Class<?> type) {
        String name = type.getSimpleName();
        int lambda = name.indexOf("$$");
        return lambda > 0 ? name.substring(0, lambda) : name;
    }
}