package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.controller;


import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.StatsDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.DemoDataService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.QueryDemoService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Endpoints that exist to produce interesting query patterns for KraftPulse. */
@RestController
@RequestMapping("/api/demo")
public class QueryDemoController {

    private static final int MAX_LIMIT = 200;

    private final QueryDemoService queries;
    private final DemoDataService data;

    public QueryDemoController(QueryDemoService queries, DemoDataService data) {
        this.queries = queries;
        this.data = data;
    }

    /** POST /api/demo/seed?todos=200 */
    @PostMapping("/seed")
    public Map<String, Integer> seed(@RequestParam(name = "todos", defaultValue = "100") int todos) {
        return data.seed(Math.min(Math.max(todos, 1), 2000));
    }

    @DeleteMapping("/reset")
    public Map<String, String> reset() {
        data.reset();
        return Map.of("status", "cleared");
    }

    @GetMapping("/queries/n-plus-one")
    public StatsDtos.QueryDemoResponse nPlusOne(@RequestParam(defaultValue = "50") int limit) {
        return queries.nPlusOne(clamp(limit));
    }

    @GetMapping("/queries/join-fetch")
    public StatsDtos.QueryDemoResponse joinFetch(@RequestParam(defaultValue = "50") int limit) {
        return queries.joinFetch(clamp(limit));
    }

    @GetMapping("/queries/aggregate")
    public StatsDtos.QueryDemoResponse aggregate(@RequestParam(defaultValue = "50") int limit) {
        return queries.aggregate(clamp(limit));
    }

    @GetMapping("/queries/slow")
    public StatsDtos.SlowQueryResponse slow() {
        return queries.slowCrossJoin();
    }

    private int clamp(int limit) {
        return Math.min(Math.max(limit, 1), MAX_LIMIT);
    }
}