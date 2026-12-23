package com.bowerzlabs.kraftpulse.springboot.web.queries;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationQueryEvent;
import com.bowerzlabs.kraftpulse.shared.response.PagedTelemetryResponse;
import com.bowerzlabs.kraftpulse.shared.response.query.ApplicationQueryEventResponse;
import com.bowerzlabs.kraftpulse.shared.response.query.ApplicationQueryEventSummary;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import com.bowerzlabs.kraftpulse.springboot.web.ListParams;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@RestController
@RequestMapping("/kraft/pulse/api/queries")
public class KraftPulseQueriesController {

    private static final Set<String> FLAGS = Set.of("slow", "nplus1", "error");
    private static final Set<String> OPERATIONS = Set.of("SELECT", "INSERT", "UPDATE", "DELETE");

    private final KraftPulseEventStore store;

    public KraftPulseQueriesController(KraftPulseEventStore store) {
        this.store = store;
    }

    @GetMapping
    public PagedTelemetryResponse<ApplicationQueryEventSummary> queries(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String operation,
            @RequestParam(required = false) String flag,
            @RequestParam(required = false) String search
    ) {
        return store.queriesPage(
                ListParams.page(page),
                ListParams.size(size),
                ListParams.oneOf(operation, OPERATIONS),
                ListParams.oneOf(flag, FLAGS),
                ListParams.text(search, 100)
        );
    }

    @GetMapping("/{id}")
    public ApplicationQueryEventResponse details(@PathVariable String id) {
        return store.findQueryById(id)
                .map(ApplicationQueryEventResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Query not found: " + id));
    }
}