package com.bowerzlabs.kraftpulse.springboot.web.requests;

import com.bowerzlabs.kraftpulse.shared.response.PagedTelemetryResponse;
import com.bowerzlabs.kraftpulse.shared.response.requests.InboundHttpEventDetailResponse;
import com.bowerzlabs.kraftpulse.shared.response.requests.InboundHttpEventSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/kraft/pulse/api/requests")
public class KraftPulseInboundRequestsController {

    private static final Set<String> STATUS_FILTERS = Set.of("2xx", "3xx", "4xx", "5xx", "error");
    private static final int MAX_PAGE_SIZE = 200;
    private static final int MAX_SEARCH_LENGTH = 100;

    private final KraftPulseEventStore kraftPulseEventStore;
    private final Logger logger = LoggerFactory.getLogger(this.getClass());

    public KraftPulseInboundRequestsController(KraftPulseEventStore kraftPulseEventStore) {
        this.kraftPulseEventStore = kraftPulseEventStore;
    }

    @GetMapping
    public PagedTelemetryResponse<InboundHttpEventSummaryResponse> requests(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search
    ) {
        String statusFilter = status != null && STATUS_FILTERS.contains(status.toLowerCase())
                ? status.toLowerCase() : null;
        String searchFilter = blankToNull(search);
        if (searchFilter != null && searchFilter.length() > MAX_SEARCH_LENGTH) {
            searchFilter = searchFilter.substring(0, MAX_SEARCH_LENGTH);
        }

        return kraftPulseEventStore.recentRequestsPage(
                Math.max(page, 1),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                blankToNull(method),
                statusFilter,
                searchFilter
        );
    }

    @GetMapping("/{eventId}")
    public InboundHttpEventDetailResponse requestDetails(@PathVariable("eventId") String eventId) {
        InboundHttpEventDetailResponse detail = kraftPulseEventStore.requestByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Request trace not found for ID: " + eventId));
        logger.debug("Loaded inbound request details for eventId={}", eventId);
        return detail;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

}