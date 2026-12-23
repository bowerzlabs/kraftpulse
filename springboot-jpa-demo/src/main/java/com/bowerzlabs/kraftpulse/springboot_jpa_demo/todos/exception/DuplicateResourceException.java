package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception;

public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}