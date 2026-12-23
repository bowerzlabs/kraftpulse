package com.bowerzlabs.kraftpulse.springboot.aop.scheduled;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.boot.ApplicationRunner;
import org.springframework.util.StringUtils;

import java.lang.reflect.Method;
import java.util.Objects;

/** Captures @Async methods, ApplicationRunner / CommandLineRunner beans and @TrackedJob methods. */
@Aspect
public class BackgroundJobCaptureAspect {

    private final JobCaptureSupport support;

    public BackgroundJobCaptureAspect(JobCaptureSupport support) {
        this.support = Objects.requireNonNull(support);
    }

    // Methods annotated with @Async. A method that is both @Scheduled and @Async is already
    // recorded by ScheduledJobCaptureAspect, so it is excluded here to avoid duplicates.
    @Around("@annotation(org.springframework.scheduling.annotation.Async)"
            + " && !@annotation(org.springframework.scheduling.annotation.Scheduled)")
    public Object aroundAsyncMethod(ProceedingJoinPoint pjp) throws Throwable {
        return support.capture(pjp, "async", "ASYNC", null);
    }

    // Public methods of classes annotated with @Async at class level
    @Around("@within(org.springframework.scheduling.annotation.Async) && execution(public * *(..))"
            + " && !@annotation(org.springframework.scheduling.annotation.Async)"
            + " && !@annotation(org.springframework.scheduling.annotation.Scheduled)")
    public Object aroundAsyncClass(ProceedingJoinPoint pjp) throws Throwable {
        return support.capture(pjp, "async", "ASYNC", null);
    }

    // ApplicationRunner and CommandLineRunner beans (the library's own core/shared/springboot packages are ignored)
    @Around("(execution(* org.springframework.boot.ApplicationRunner.run(..))"
            + " || execution(* org.springframework.boot.CommandLineRunner.run(..)))"
            + " && !within(com.bowerzlabs.kraftpulse.core..*)"
            + " && !within(com.bowerzlabs.kraftpulse.shared..*)"
            + " && !within(com.bowerzlabs.kraftpulse.springboot..*)")
    public Object aroundRunner(ProceedingJoinPoint pjp) throws Throwable {
        String type = pjp.getTarget() instanceof ApplicationRunner ? "APPLICATION_RUNNER" : "COMMAND_LINE_RUNNER";
        return support.capture(pjp, "runner", type, null);
    }

    @Around("@annotation(trackedJob)")
    public Object aroundTracked(ProceedingJoinPoint pjp, TrackedJob trackedJob) throws Throwable {
        if (!StringUtils.hasText(trackedJob.name()) && !StringUtils.hasText(trackedJob.group())) {
            return support.capture(pjp, "job", trackedJob.type(), null);
        }
        Method method = ((MethodSignature) pjp.getSignature()).getMethod();
        String name = StringUtils.hasText(trackedJob.name()) ? trackedJob.name() : method.getDeclaringClass().getSimpleName() + "#" + method.getName();
        String group = StringUtils.hasText(trackedJob.group()) ? trackedJob.group() : method.getDeclaringClass().getPackageName();
        return support.capture(pjp, "job", name, group, trackedJob.type(), null);
    }
}