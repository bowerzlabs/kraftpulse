package com.bowerzlabs.kraftpulse.shared.response.requests;

import java.util.List;

public record DatabaseSummary(int queryCount, long totalDurationMs, int slowQueryCount, List<Object> queries) {}
