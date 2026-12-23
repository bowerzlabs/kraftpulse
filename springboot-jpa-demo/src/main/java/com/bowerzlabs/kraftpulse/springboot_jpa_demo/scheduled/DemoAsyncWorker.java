package com.bowerzlabs.kraftpulse.springboot_jpa_demo.scheduled;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class DemoAsyncWorker {

    private static final Logger log = LoggerFactory.getLogger(DemoAsyncWorker.class);

    @Async
    public void processBackgroundBatch(String batchId, boolean shouldFail) {
        log.info("Running ASYNC worker [batchId={}, shouldFail={}, traceId={}]",
                batchId, shouldFail, MDC.get("traceId"));

        if (shouldFail) {
            throw new IllegalArgumentException("Simulated async failure for batch " + batchId);
        }
    }
}