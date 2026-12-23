package com.bowerzlabs.kraftpulse.springboot.web.exceptions;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationExceptionEvent;
import com.bowerzlabs.kraftpulse.shared.response.PagedTelemetryResponse;
import com.bowerzlabs.kraftpulse.shared.response.exceptions.ExceptionDetailResponse;
import com.bowerzlabs.kraftpulse.shared.response.exceptions.ExceptionSummaryResponse;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import com.bowerzlabs.kraftpulse.springboot.web.ListParams;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@RestController
@RequestMapping("/kraft/pulse/api/exceptions")
public class KraftPulseExceptionsController {

    private static final Set<String> KINDS = Set.of("request", "job");
    private static final Set<String> SORTS = Set.of("recent", "count");

    private final KraftPulseEventStore store;

    public KraftPulseExceptionsController(KraftPulseEventStore store) {
        this.store = store;
    }

    @GetMapping
    public PagedTelemetryResponse<ExceptionSummaryResponse> exceptions(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String search
    ) {
        return store.exceptionsPage(
                ListParams.page(page),
                ListParams.size(size),
                ListParams.oneOf(kind, KINDS),
                ListParams.oneOf(sort, SORTS),
                ListParams.text(search, 100)
        );
    }

    /** One exception fingerprint with its full stack trace. */
    @GetMapping("/{id}")
    public ExceptionDetailResponse details(@PathVariable String id) {
        return store.findExceptionById(id)
                .map(ExceptionDetailResponse::fromEvent)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exception not found: " + id));
    }
}