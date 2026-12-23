package com.bowerzlabs.kraftpulse.springboot.lifecycle;

import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
import com.bowerzlabs.kraftpulse.shared.model.ApplicationLifecycleEvent;
import org.springframework.boot.SpringBootVersion;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class KraftPulseLifecycleListener {

    private final KraftPulseCaptureService captureService;
    private final Environment environment;

    public KraftPulseLifecycleListener(KraftPulseCaptureService captureService, Environment environment) {
        this.captureService = captureService;
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady(ApplicationReadyEvent event) {
        long bootDurationMs = ManagementFactory.getRuntimeMXBean().getUptime();
        String appName = environment.getProperty("spring.application.name", "kraftpulse-app");

        ApplicationLifecycleEvent startupEvent = new ApplicationLifecycleEvent(
                UUID.randomUUID().toString(),
                appName,
                "READY",
                bootDurationMs,
                Arrays.asList(environment.getActiveProfiles()),
                System.getProperty("java.version"),
                SpringBootVersion.getVersion(),
                ProcessHandle.current().pid(),
                ManagementFactory.getRuntimeMXBean().getInputArguments(),
                Map.of(
                        "os.name", System.getProperty("os.name"),
                        "os.arch", System.getProperty("os.arch"),
                        "available.processors", String.valueOf(Runtime.getRuntime().availableProcessors()),
                        "max.memory.mb", String.valueOf(Runtime.getRuntime().maxMemory() / (1024 * 1024))
                ),
                Instant.now()
        );

//        captureService.captureLifecycle(startupEvent);
    }

    @EventListener(ContextClosedEvent.class)
    public void onApplicationShutdown(ContextClosedEvent event) {
        String appName = environment.getProperty("spring.application.name", "kraftpulse-app");

        ApplicationLifecycleEvent shutdownEvent = new ApplicationLifecycleEvent(
                UUID.randomUUID().toString(),
                appName,
                "SHUTTING_DOWN",
                -1,
                Arrays.asList(environment.getActiveProfiles()),
                System.getProperty("java.version"),
                SpringBootVersion.getVersion(),
                ProcessHandle.current().pid(),
                List.of(),
                Map.of(),
                Instant.now()
        );

//        captureService.captureLifecycle(shutdownEvent);

    }
}