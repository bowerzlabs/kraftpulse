package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Mutable so Spring can bind it, and so a rejected form can be shown again with what the person typed. */
public class TodoForm {

    @NotBlank(message = "Enter a title.")
    @Size(max = 200, message = "Keep the title to 200 characters or fewer.")
    private String title;

    @Size(max = 2000, message = "Keep the description to 2,000 characters or fewer.")
    private String description;

    @NotNull(message = "Choose a status.")
    private TodoStatus status = TodoStatus.OPEN;

    @NotNull(message = "Choose a priority.")
    private Priority priority = Priority.MEDIUM;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDate;

    private Long categoryId;

    /** Comma-separated. */
    @Size(max = 500, message = "Keep the tags to 500 characters or fewer.")
    private String tags;

    public static TodoForm empty() {
        return new TodoForm();
    }

    public static TodoForm from(TodoDtos.TodoResponse todo) {
        TodoForm form = new TodoForm();
        form.title = todo.title();
        form.description = todo.description();
        form.status = todo.status();
        form.priority = todo.priority();
        form.dueDate = todo.dueDate();
        form.categoryId = todo.category() == null ? null : todo.category().id();
        form.tags = String.join(", ", todo.tags());
        return form;
    }

    public TodoDtos.CreateTodoRequest toCreateRequest() {
        return new TodoDtos.CreateTodoRequest(title, blankToNull(description), priority, dueDate, categoryId, tagSet());
    }

    public TodoDtos.UpdateTodoRequest toUpdateRequest() {
        return new TodoDtos.UpdateTodoRequest(title, blankToNull(description), status, priority, dueDate, categoryId, tagSet());
    }

    public Set<String> tagSet() {
        if (tags == null || tags.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(tags.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public TodoStatus getStatus() { return status; }
    public void setStatus(TodoStatus status) { this.status = status; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
}