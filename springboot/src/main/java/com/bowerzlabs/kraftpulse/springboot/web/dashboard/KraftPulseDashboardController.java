package com.bowerzlabs.kraftpulse.springboot.web.dashboard;

import com.bowerzlabs.kraftpulse.shared.response.ApplicationDetails;
import com.bowerzlabs.kraftpulse.shared.response.DashboardMetricsResponse;
import com.bowerzlabs.kraftpulse.shared.response.PagedTelemetryResponse;
import com.bowerzlabs.kraftpulse.shared.response.exceptions.ExceptionSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.jobs.ScheduledJobSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.overview.OverviewResponse;
import com.bowerzlabs.kraftpulse.shared.response.requests.InboundHttpEventSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import com.bowerzlabs.kraftpulse.springboot.metadata.ApplicationDetailsProvider;
import com.bowerzlabs.kraftpulse.springboot.web.DashboardMetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;


@RestController
@RequestMapping("/kraft/pulse/api")
public class KraftPulseDashboardController {

    private final KraftPulseEventStore kraftPulseEventStore;
    private final ApplicationDetailsProvider applicationDetailsProvider;
    private final DashboardMetricsService metricsService;
    private final Logger logger = LoggerFactory.getLogger(this.getClass());

    public KraftPulseDashboardController(
            KraftPulseEventStore kraftPulseEventStore,
            ApplicationDetailsProvider applicationDetailsProvider
    ) {
        this.kraftPulseEventStore = kraftPulseEventStore;
        this.applicationDetailsProvider = applicationDetailsProvider;
        this.metricsService = new DashboardMetricsService(kraftPulseEventStore);
    }

    @GetMapping("/metrics")
    public DashboardMetricsResponse metrics(@RequestParam(defaultValue = "6h") String range) {
        try {
            return metricsService.compute(range);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    // ---- overview() and appDetails() are unchanged from your version ----
    @GetMapping("/overview")
    public OverviewResponse overview() {
        Instant now = Instant.now();
        Instant oneHourAgo = now.minus(1, ChronoUnit.HOURS);
        Instant twentyFourHoursAgo = now.minus(24, ChronoUnit.HOURS);

        PagedTelemetryResponse<InboundHttpEventSummaryResponse> paged24h =
                kraftPulseEventStore.requestsSince(twentyFourHoursAgo, 500);

        List<InboundHttpEventSummaryResponse> events = paged24h.content();

        long total24h = events.size();
        long total1h = events.stream().filter(e -> e.timestamp().isAfter(oneHourAgo)).count();
        double avgDuration = events.stream().mapToLong(InboundHttpEventSummaryResponse::durationMs).average().orElse(0.0);
        long errorCount = events.stream()
                .filter(e -> (e.statusCode() != null && e.statusCode() >= 400) || e.hasException()).count();
        double errorRate = total24h > 0 ? ((double) errorCount / total24h) * 100.0 : 0.0;
        long exceptionCount = events.stream().filter(InboundHttpEventSummaryResponse::hasException).count();

        List<ExceptionSummaryResponse> recentExceptions = events.stream()
                .filter(InboundHttpEventSummaryResponse::hasException)
                .limit(10)
                .map(e -> new ExceptionSummaryResponse(
                        e.eventId(), e.traceId(), "RuntimeException", "RuntimeException",
                        "Exception captured during request execution",
                        e.controllerClass() != null ? e.controllerClass() : "UnknownController",
                        e.handlerMethod() != null ? e.handlerMethod() : "unknownMethod",
                        0, e.method().name(), e.path(), 1L, e.timestamp()))
                .toList();

        List<InboundHttpEventSummaryResponse> recentRequests = events.stream().limit(20).toList();
        List<ScheduledJobSummaryResponse> recentScheduledJobs = kraftPulseEventStore.recentScheduledJobs(20);

        logger.info("Serving overview telemetry metrics for dashboard.");

        return new OverviewResponse(total1h, total24h, errorRate, avgDuration, exceptionCount,
                recentRequests, recentExceptions, recentScheduledJobs);
    }

    @GetMapping("/app/details")
    public ApplicationDetails appDetails() {
        String kraftPulseVersion = KraftPulseDashboardController.class.getPackage().getImplementationVersion();
        if (kraftPulseVersion == null || kraftPulseVersion.isBlank()) {
            kraftPulseVersion = "1.0.0-dev";
        }
        logger.info("Serving application metadata details.");
        return applicationDetailsProvider.getDetails(kraftPulseVersion);
    }
}