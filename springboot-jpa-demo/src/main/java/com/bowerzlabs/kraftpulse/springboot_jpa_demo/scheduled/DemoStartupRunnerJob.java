package com.bowerzlabs.kraftpulse.springboot_jpa_demo.scheduled;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DemoStartupRunnerJob implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoStartupRunnerJob.class);

    private final DemoAsyncWorker asyncWorker;

    public DemoStartupRunnerJob(DemoAsyncWorker asyncWorker) {
        this.asyncWorker = asyncWorker;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Running APPLICATION_RUNNER startup job [traceId={}]", MDC.get("traceId"));
        // Invoked on a Spring bean proxy so @Async is intercepted on its own executor thread
        asyncWorker.processBackgroundBatch("startup-batch-1", false);
        asyncWorker.processBackgroundBatch("startup-batch-2", true);
    }
}