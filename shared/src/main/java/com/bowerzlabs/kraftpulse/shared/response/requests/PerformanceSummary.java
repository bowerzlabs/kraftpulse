package com.bowerzlabs.kraftpulse.shared.response.requests;

import java.util.List;

public record PerformanceSummary(long totalDurationMs, long databaseDurationMs, long outboundDurationMs, long cacheDurationMs, long applicationDurationMs, long criticalPathDurationMs, List<String> criticalPath, boolean slow) {}
