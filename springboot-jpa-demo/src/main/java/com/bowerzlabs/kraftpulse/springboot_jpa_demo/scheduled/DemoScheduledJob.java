package com.bowerzlabs.kraftpulse.springboot_jpa_demo.scheduled;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DemoScheduledJob {

    private static final Logger log = LoggerFactory.getLogger(DemoScheduledJob.class);

    private int fixedDelayCount = 0;
    private int cronCount = 0;

    @Scheduled(fixedDelay = 15000, initialDelay = 3000)
    public void runHeartbeatMaintenance() {
        int currentRun = ++fixedDelayCount;
//        log.info("Running FIXED_DELAY job [run={}, traceId={}]", currentRun, MDC.get("traceId"));
    }

    @Scheduled(cron = "*/20 * * * * *")
    public void runCronReconciliation() {
        int currentRun = ++cronCount;
//        log.info("Running CRON job [run={}, traceId={}]", currentRun, MDC.get("traceId"));

        // Fails every 2nd run to test FAILED job capture + correlated exception capture
        if (currentRun % 2 == 0) {
            throw new IllegalStateException("Simulated cron reconciliation failure on run #" + currentRun);
        }
    }
}