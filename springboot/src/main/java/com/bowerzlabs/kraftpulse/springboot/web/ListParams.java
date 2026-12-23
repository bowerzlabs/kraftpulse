package com.bowerzlabs.kraftpulse.springboot.web;

import java.util.Set;

/** Small helpers for validating list-endpoint query parameters. */
public final class ListParams {

    public static final int MAX_PAGE_SIZE = 200;

    private ListParams() {}

    public static int page(int page) {
        return Math.max(page, 1);
    }

    public static int size(int size) {
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }

    /** Trimmed text, or null when blank. Cut to {@code maxLength}. */
    public static String text(String value, int maxLength) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    /** The allowed value matching {@code value} ignoring case, or null when it isn't allowed. */
    public static String oneOf(String value, Set<String> allowed) {
        if (value == null) return null;
        for (String candidate : allowed) {
            if (candidate.equalsIgnoreCase(value.trim())) return candidate;
        }
        return null;
    }
}