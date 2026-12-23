package com.bowerzlabs.kraftpulse.springboot.aop.scheduled;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.util.StringUtils;

import java.util.Objects;

/** @Scheduled jobs: cron, fixedRate and fixedDelay. */
@Aspect
public class ScheduledJobCaptureAspect {

    private final JobCaptureSupport support;

    public ScheduledJobCaptureAspect(JobCaptureSupport support) {
        this.support = Objects.requireNonNull(support);
    }

    @Around("@annotation(scheduled)")
    public Object aroundScheduled(ProceedingJoinPoint pjp, Scheduled scheduled) throws Throwable {
        ScheduleTrigger trigger = parseTrigger(scheduled);
        return support.capture(pjp, "scheduled", trigger.executionType(), trigger.expression());
    }

    private ScheduleTrigger parseTrigger(Scheduled s) {
        if (StringUtils.hasText(s.cron())) return new ScheduleTrigger("CRON", s.cron());
        if (s.fixedRate() > 0) return new ScheduleTrigger("FIXED_RATE", "fixedRate=" + s.fixedRate());
        if (StringUtils.hasText(s.fixedRateString())) return new ScheduleTrigger("FIXED_RATE", "fixedRate=" + s.fixedRateString());
        if (s.fixedDelay() > 0) return new ScheduleTrigger("FIXED_DELAY", "fixedDelay=" + s.fixedDelay());
        if (StringUtils.hasText(s.fixedDelayString())) return new ScheduleTrigger("FIXED_DELAY", "fixedDelay=" + s.fixedDelayString());
        return new ScheduleTrigger("SCHEDULED", null);
    }

    private record ScheduleTrigger(String executionType, String expression) {}
}