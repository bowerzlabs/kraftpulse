package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support;

import java.util.List;

public final class Nav {

    public record Item(String key, String href, String label) {
    }

    private static final List<Item> ITEMS = List.of(
            new Item("overview", "/", "Overview"),
            new Item("todos", "/todos", "Tasks"),
            new Item("categories", "/categories", "Categories"),
            new Item("tags", "/tags", "Tags"),
            new Item("demo", "/demo", "Query lab"));

    private Nav() {
    }

    public static List<Item> items() {
        return ITEMS;
    }
}