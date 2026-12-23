package com.bowerzlabs.kraftpulse.springboot.aop.scheduled;

import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Replace the bean that currently creates ScheduledJobCaptureAspect with this one. */
@Configuration(proxyBeanMethods = false)
public class KraftPulseJobCaptureConfiguration {

    @Bean
    JobCaptureSupport kraftPulseJobCaptureSupport(KraftPulseCaptureService captureService,
                                                  TraceProvider traceProvider,
                                                  @Value("${spring.application.name:application}") String applicationName) {
        return new JobCaptureSupport(captureService, traceProvider, applicationName);
    }

    @Bean
    ScheduledJobCaptureAspect kraftPulseScheduledJobCaptureAspect(JobCaptureSupport support) {
        return new ScheduledJobCaptureAspect(support);
    }

    @Bean
    BackgroundJobCaptureAspect kraftPulseBackgroundJobCaptureAspect(JobCaptureSupport support) {
        return new BackgroundJobCaptureAspect(support);
    }
}