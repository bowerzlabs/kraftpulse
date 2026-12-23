package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds list URLs that keep the current filters, sort and page size. */
public final class ListLinks {

    private final String basePath;
    private final Map<String, String> filters;
    private final String sort;
    private final int size;
    private final int page;

    private ListLinks(String basePath, Map<String, String> filters, String sort, int size, int page) {
        this.basePath = basePath;
        this.filters = filters;
        this.sort = sort;
        this.size = size;
        this.page = page;
    }

    public static ListLinks of(String basePath, TodoDtos.TodoFilter f, String sort, int size, int page) {
        Map<String, String> filters = new LinkedHashMap<>();
        put(filters, "q", f.q());
        put(filters, "status", f.status() == null ? null : f.status().name());
        put(filters, "priority", f.priority() == null ? null : f.priority().name());
        put(filters, "categoryId", f.categoryId() == null ? null : String.valueOf(f.categoryId()));
        put(filters, "tag", f.tag());
        put(filters, "dueBefore", f.dueBefore() == null ? null : f.dueBefore().toString());
        put(filters, "dueAfter", f.dueAfter() == null ? null : f.dueAfter().toString());
        return new ListLinks(basePath, filters, sort, size, page);
    }

    private static void put(Map<String, String> map, String key, String value) {
        if (value != null && !value.isBlank()) {
            map.put(key, value.trim());
        }
    }

    public boolean hasFilters() {
        return !filters.isEmpty();
    }

    public String sortValue() {
        return sort;
    }

    public int size() {
        return size;
    }

    /** URL of the page being shown. Used as the "return to" target after an action. */
    public String current() {
        return page(page);
    }

    public String page(int target) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(basePath);
        filters.forEach((key, value) -> builder.queryParam(key, value));
        builder.queryParam("sort", sort);
        builder.queryParam("size", size);
        if (target > 0) {
            builder.queryParam("page", target);
        }
        return builder.build().encode().toUriString();
    }

    /** Up to five page numbers around the current one. */
    public List<Integer> window(int current, int totalPages) {
        int start = Math.max(0, current - 2);
        int end = Math.min(totalPages - 1, start + 4);
        start = Math.max(0, end - 4);
        List<Integer> pages = new ArrayList<>();
        for (int i = start; i <= end; i++) {
            pages.add(i);
        }
        return pages;
    }
}