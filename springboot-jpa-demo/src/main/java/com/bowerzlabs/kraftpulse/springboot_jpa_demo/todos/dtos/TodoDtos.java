package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public final class TodoDtos {

    private TodoDtos() {
    }

    // ---------- requests ----------

    public record CreateTodoRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description,
            Priority priority,
            LocalDate dueDate,
            Long categoryId,
            Set<@NotBlank @Size(max = 50) String> tags
    ) {
    }

    public record UpdateTodoRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description,
            @NotNull TodoStatus status,
            @NotNull Priority priority,
            LocalDate dueDate,
            Long categoryId,
            Set<@NotBlank @Size(max = 50) String> tags
    ) {
    }

    public record UpdateStatusRequest(@NotNull TodoStatus status) {
    }

    public record BulkCompleteRequest(@NotEmpty List<Long> ids) {
    }

    /** Bound from query parameters: ?status=OPEN&priority=HIGH&tag=bug&q=report ... */
    public record TodoFilter(
            TodoStatus status,
            Priority priority,
            Long categoryId,
            String tag,
            String q,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueBefore,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueAfter
    ) {

    }

    // ---------- responses ----------

    /** Lightweight shape used by list endpoints. */
    public record TodoSummaryResponse(
            Long id,
            String title,
            TodoStatus status,
            Priority priority,
            LocalDate dueDate,
            String category,
            List<String> tags
    ) {
    }

    /** Full shape used by detail endpoints. */
    public record TodoResponse(
            Long id,
            String title,
            String description,
            TodoStatus status,
            Priority priority,
            LocalDate dueDate,
            Instant completedAt,
            CategoryDtos.CategoryResponse category,
            List<String> tags,
            List<CommentDtos.CommentResponse> comments,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}