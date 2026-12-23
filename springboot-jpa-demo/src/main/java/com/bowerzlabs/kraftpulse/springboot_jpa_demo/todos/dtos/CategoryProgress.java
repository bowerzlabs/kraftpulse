package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos;

public record CategoryProgress(String category, Long total, Long completed) {
}