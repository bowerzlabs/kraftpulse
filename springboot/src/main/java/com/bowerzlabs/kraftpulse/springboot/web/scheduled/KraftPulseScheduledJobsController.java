package com.bowerzlabs.kraftpulse.springboot.web.scheduled;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationJobScheduledJobEvent;
import com.bowerzlabs.kraftpulse.shared.response.PagedTelemetryResponse;
import com.bowerzlabs.kraftpulse.shared.response.jobs.ScheduledJobDetailResponse;
import com.bowerzlabs.kraftpulse.shared.response.jobs.ScheduledJobSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import com.bowerzlabs.kraftpulse.springboot.web.ListParams;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

/** Scheduled, async, runner and tracked jobs. */
@RestController
@RequestMapping("/kraft/pulse/api/scheduled")
public class KraftPulseScheduledJobsController {

    private static final Set<String> STATUSES = Set.of("success", "failed");

    private final KraftPulseEventStore store;

    public KraftPulseScheduledJobsController(KraftPulseEventStore store) {
        this.store = store;
    }

    @GetMapping
    public PagedTelemetryResponse<ScheduledJobSummaryResponse> jobs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String search
    ) {
        return store.scheduledJobsPage(
                ListParams.page(page),
                ListParams.size(size),
                ListParams.oneOf(status, STATUSES),
                ListParams.text(type, 40),
                ListParams.text(search, 100)
        );
    }

    
    @GetMapping("/{id}")
    public ScheduledJobDetailResponse details(@PathVariable String id) {
        return store.findScheduledJobById(id)
                .map(ScheduledJobDetailResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job run not found: " + id));
    }


}