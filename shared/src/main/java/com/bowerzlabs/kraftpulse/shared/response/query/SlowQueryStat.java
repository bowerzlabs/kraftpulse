package com.bowerzlabs.kraftpulse.shared.response.query;

/**
 * One normalized query aggregated over a time window.
 *
 * @param query     Normalized SQL text, used as the grouping key.
 * @param location  Repository class and method that ran it (e.g. "FlightRepository#findUpcoming"), or null.
 * @param count     Number of executions in the window.
 * @param slowestMs Duration of the slowest execution.
 * @param avgMs     Average duration across executions.
 * @param slowestId Id of the slowest execution, for linking to its detail page.
 */
public record SlowQueryStat(
        String query,
        String location,
        long count,
        long slowestMs,
        double avgMs,
        String slowestId
) {}