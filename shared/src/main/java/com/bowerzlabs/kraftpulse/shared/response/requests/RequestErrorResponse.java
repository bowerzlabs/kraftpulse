package com.bowerzlabs.kraftpulse.shared.response.requests;

public record RequestErrorResponse(String type, String message, String stacktrace, String originClass, String originMethod, int occurrenceCount, String firstSeen, String lastSeen) {}
