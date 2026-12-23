package com.bowerzlabs.kraftpulse.shared.response.requests;

import java.util.List;
import java.util.Map;

public record WaterfallNode(String spanId, String parentSpanId, String type, String name, long durationMs, long startOffsetMs, Map<String, String> attributes, List<WaterfallNode> children) {}
