package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support;

import org.springframework.data.domain.Sort;

import java.util.List;

/** The orderings the task list offers. Anything else falls back to the default, so a bad URL cannot break the query. */
public final class Sorts {

    public static final String DEFAULT = "createdAt,desc";

    public record Option(String value, String label) {
    }

    public static final List<Option> OPTIONS = List.of(
            new Option("createdAt,desc", "Newest first"),
            new Option("createdAt,asc", "Oldest first"),
            new Option("title,asc", "Title, A to Z"),
            new Option("dueDate,asc", "Due soonest"),
            new Option("dueDate,desc", "Due latest"));

    private Sorts() {
    }

    public static String normalise(String value) {
        return OPTIONS.stream().anyMatch(o -> o.value().equals(value)) ? value : DEFAULT;
    }

    public static Sort.Order parse(String value) {
        String[] parts = normalise(value).split(",");
        return new Sort.Order(Sort.Direction.fromString(parts[1]), parts[0]);
    }
}