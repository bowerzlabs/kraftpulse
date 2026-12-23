package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support;

import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

import java.util.LinkedHashMap;
import java.util.Map;

/** Flattens validation results into field name to message, which is what the templates read. */
public final class FormErrors {

    private FormErrors() {
    }

    public static Map<String, String> of(BindingResult binding) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : binding.getFieldErrors()) {
            errors.putIfAbsent(error.getField(),
                    error.isBindingFailure() ? "Enter a valid value." : error.getDefaultMessage());
        }
        for (ObjectError error : binding.getGlobalErrors()) {
            errors.putIfAbsent("form", error.getDefaultMessage());
        }
        return errors;
    }
}