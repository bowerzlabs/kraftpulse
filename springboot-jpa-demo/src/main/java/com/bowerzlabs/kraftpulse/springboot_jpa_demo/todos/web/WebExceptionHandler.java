package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Error pages for the HTML screens. The JSON API keeps its own handler in the exception package. */
@ControllerAdvice(basePackages = "com.bowerzlabs.portfolio.todo.web")
public class WebExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(ResourceNotFoundException ex, Model model) {
        model.addAttribute("message", ex.getMessage());
        return "error/errorNotFound";
    }
}