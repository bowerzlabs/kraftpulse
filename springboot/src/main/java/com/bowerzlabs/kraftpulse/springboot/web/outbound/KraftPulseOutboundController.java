
package com.bowerzlabs.kraftpulse.springboot.web.outbound;

import com.bowerzlabs.kraftpulse.shared.response.PagedTelemetryResponse;
import com.bowerzlabs.kraftpulse.shared.response.outbound.OutboundHttpEventDetailResponse;
import com.bowerzlabs.kraftpulse.shared.response.outbound.OutboundHttpEventSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.response.outbound.RequestOutboundCallsResponse;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/kraft/pulse/api")
public class KraftPulseOutboundController {

    private static final Set<String> STATUS_FILTERS =
            Set.of("2xx", "3xx", "4xx", "5xx", "error");

    private static final int MAX_PAGE_SIZE = 200;
    private static final int MAX_SEARCH_LENGTH = 100;

    private final KraftPulseEventStore store;

    public KraftPulseOutboundController(KraftPulseEventStore store) {
        this.store = store;
    }


    /**
     * Paginated outbound calls across all requests.
     */
    @GetMapping("/outbound")
    public PagedTelemetryResponse<OutboundHttpEventSummaryResponse> outbound(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search
    ) {
        String statusFilter = status != null && STATUS_FILTERS.contains(status.toLowerCase())
                ? status.toLowerCase()
                : null;

        String searchFilter = blankToNull(search);

        if (searchFilter != null && searchFilter.length() > MAX_SEARCH_LENGTH) {
            searchFilter = searchFilter.substring(0, MAX_SEARCH_LENGTH);
        }

        return store.outboundPage(
                Math.max(page, 1),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                blankToNull(method),
                statusFilter,
                searchFilter
        );
    }

    @GetMapping("/outbound/{id}")
    public ResponseEntity<OutboundHttpEventDetailResponse> details(
            @PathVariable String id
    ) {
        return store.findOutboundById(id)
                .map(OutboundHttpEventDetailResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Outbound calls belonging to one inbound request.
     */
    @GetMapping("/requests/{requestId}/outbound")
    public RequestOutboundCallsResponse forRequest(
            @PathVariable String requestId
    ) {
        return RequestOutboundCallsResponse.of(
                store.findByRequestId(requestId).stream()
                        .map(OutboundHttpEventSummaryResponse::from)
                        .toList()
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
