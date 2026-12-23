package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Object id) {
        super(resource + " not found: " + id);
    }
}