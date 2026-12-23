package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.controller;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CommentDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.PageResponse;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.StatsDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.CommentService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.TodoService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/todos")
public class TodoController {

    private final TodoService todos;
    private final CommentService comments;

    public TodoController(TodoService todos, CommentService comments) {
        this.todos = todos;
        this.comments = comments;
    }

    @PostMapping
    public ResponseEntity<TodoDtos.TodoResponse> create(@Valid @RequestBody TodoDtos.CreateTodoRequest request) {
        TodoDtos.TodoResponse created = todos.create(request);
        return ResponseEntity.created(URI.create("/api/todos/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    public TodoDtos.TodoResponse get(@PathVariable Long id) {
        return todos.get(id);
    }

    /** GET /api/todos?status=OPEN&tag=bug&q=report&dueBefore=2026-12-31&page=0&size=20&sort=dueDate,asc */
    @GetMapping
    public PageResponse<TodoDtos.TodoSummaryResponse> search(
            TodoDtos.TodoFilter filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return todos.search(filter, pageable);
    }

    @PutMapping("/{id}")
    public TodoDtos.TodoResponse update(@PathVariable Long id, @Valid @RequestBody TodoDtos.UpdateTodoRequest request) {
        return todos.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public TodoDtos.TodoSummaryResponse changeStatus(@PathVariable Long id, @Valid @RequestBody TodoDtos.UpdateStatusRequest request) {
        return todos.changeStatus(id, request.status());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        todos.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/overdue")
    public List<TodoDtos.TodoSummaryResponse> overdue() {
        return todos.overdue();
    }

    @GetMapping("/recent")
    public List<TodoDtos.TodoSummaryResponse> recent() {
        return todos.recent();
    }

    @GetMapping("/stats")
    public StatsDtos.TodoStatsResponse stats() {
        return todos.stats();
    }

    @PostMapping("/bulk-complete")
    public Map<String, Integer> bulkComplete(@Valid @RequestBody TodoDtos.BulkCompleteRequest request) {
        return Map.of("updated", todos.completeAll(request.ids()));
    }

    @DeleteMapping("/archived")
    public Map<String, Integer> cleanupArchived(@RequestParam(defaultValue = "30") int olderThanDays) {
        return Map.of("deleted", todos.deleteArchivedOlderThan(olderThanDays));
    }

    // ----- comments (nested) -----

    @GetMapping("/{todoId}/comments")
    public List<CommentDtos.CommentResponse> comments(@PathVariable Long todoId) {
        return comments.list(todoId);
    }

    @PostMapping("/{todoId}/comments")
    public ResponseEntity<CommentDtos.CommentResponse> addComment(@PathVariable Long todoId,
                                                                  @Valid @RequestBody CommentDtos.CommentRequest request) {
        CommentDtos.CommentResponse created = comments.add(todoId, request);
        return ResponseEntity.created(URI.create("/api/todos/" + todoId + "/comments/" + created.id())).body(created);
    }

    @DeleteMapping("/{todoId}/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long todoId, @PathVariable Long commentId) {
        comments.delete(todoId, commentId);
        return ResponseEntity.noContent().build();
    }
}