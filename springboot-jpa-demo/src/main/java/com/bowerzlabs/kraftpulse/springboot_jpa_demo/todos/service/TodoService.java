package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.*;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Tag;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Todo;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.ResourceNotFoundException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.mapper.TodoMapper;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class TodoService {
    private static final Logger log = LoggerFactory.getLogger(TodoService.class);

    private final TodoRepository todos;
    private final CategoryRepository categories;
    private final TagRepository tags;
    private final RestClient restClient;
    private final String outboundBaseUrl;

    public TodoService(
            TodoRepository todos,
            CategoryRepository categories,
            TagRepository tags,
            RestClient restClient,
            @Value("${demo.outbound.url:https://jsonplaceholder.typicode.com/todos/{id}}") String outboundBaseUrl
    ) {
        this.todos = todos;
        this.categories = categories;
        this.tags = tags;
        this.restClient = restClient;
        this.outboundBaseUrl = outboundBaseUrl;
    }

    // ------------------------------------------------------------------ reads

    public TodoDtos.TodoResponse get(Long id) {
        return TodoMapper.toResponse(
                todos.findWithAllById(id).orElseThrow(() -> new ResourceNotFoundException("Todo", id)));
    }

    public PageResponse<TodoDtos.TodoSummaryResponse> search(TodoDtos.TodoFilter filter, Pageable pageable) {
        fetchExternalReference(pageable.getPageNumber() + 1);
        return PageResponse.from(
                todos.findAll(TodoSpecifications.from(filter), pageable).map(TodoMapper::toSummary));
    }

    public List<TodoDtos.TodoSummaryResponse> overdue() {
        return todos.findByDueDateBeforeAndStatusNotIn(LocalDate.now(), List.of(TodoStatus.DONE, TodoStatus.ARCHIVED))
                .stream().map(TodoMapper::toSummary).toList();
    }

    public List<TodoDtos.TodoSummaryResponse> recent() {
        return todos.findTop5ByStatusNotOrderByCreatedAtDesc(TodoStatus.ARCHIVED)
                .stream().map(TodoMapper::toSummary).toList();
    }

    public StatsDtos.TodoStatsResponse stats() {
        Map<TodoStatus, Long> byStatus = new EnumMap<>(TodoStatus.class);
        for (TodoStatus s : TodoStatus.values()) {
            byStatus.put(s, 0L);
        }
        todos.countGroupedByStatus().forEach(row -> byStatus.put(row.getStatus(), row.getTotal()));

        Map<Priority, Long> byPriority = new EnumMap<>(Priority.class);
        for (Priority p : Priority.values()) {
            byPriority.put(p, 0L);
        }
        todos.countGroupedByPriority().forEach(row -> byPriority.put(row.getPriority(), row.getTotal()));

        List<CategoryProgress> byCategory = categories.findProgress();
        return new StatsDtos.TodoStatsResponse(todos.count(), todos.countOverdueNative(), byStatus, byPriority, byCategory);
    }

    // ----------------------------------------------------------------- writes

    @Transactional
    public TodoDtos.TodoResponse create(TodoDtos.CreateTodoRequest request) {
        Todo todo = new Todo();
        apply(todo, request.title(), request.description(), request.priority(),
                request.dueDate(), request.categoryId(), request.tags());
        return TodoMapper.toResponse(todos.save(todo));
    }

    @Transactional
    public TodoDtos.TodoResponse update(Long id, TodoDtos.UpdateTodoRequest request) {
        Todo todo = todos.findWithAllById(id).orElseThrow(() -> new ResourceNotFoundException("Todo", id));
        apply(todo, request.title(), request.description(), request.priority(),
                request.dueDate(), request.categoryId(), request.tags());
        todo.changeStatus(request.status());
        return TodoMapper.toResponse(todo);
    }

    @Transactional
    public TodoDtos.TodoSummaryResponse changeStatus(Long id, TodoStatus status) {
        Todo todo = todos.findById(id).orElseThrow(() -> new ResourceNotFoundException("Todo", id));
        todo.changeStatus(status);
        return TodoMapper.toSummary(todo);
    }

    @Transactional
    public void delete(Long id) {
        Todo todo = todos.findById(id).orElseThrow(() -> new ResourceNotFoundException("Todo", id));
        todos.delete(todo);
    }

    /** Single bulk UPDATE statement. */
    @Transactional
    public int completeAll(List<Long> ids) {
        Instant now = Instant.now();
        return todos.updateStatusByIds(ids, TodoStatus.DONE, now, now);
    }

    /** Loads then deletes entities one by one (cascades comments and join rows). */
    @Transactional
    public int deleteArchivedOlderThan(int days) {
        Instant before = Instant.now().minus(Duration.ofDays(days));
        List<Todo> stale = todos.findByStatusAndUpdatedAtBefore(TodoStatus.ARCHIVED, before);
        todos.deleteAll(stale);
        return stale.size();
    }

    // ---------------------------------------------------------------- helpers

    private void apply(Todo todo, String title, String description, Priority priority,
                       LocalDate dueDate, Long categoryId, Set<String> tagNames) {
        todo.setTitle(title.trim());
        todo.setDescription(description);
        if (priority != null) {
            todo.setPriority(priority);
        }
        todo.setDueDate(dueDate);
        todo.setCategory(categoryId == null ? null
                : categories.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", categoryId)));
        todo.getTags().clear();
        todo.getTags().addAll(resolveTags(tagNames));
    }

    /** Finds existing tags in one query and creates the missing ones. */
    private Set<Tag> resolveTags(Set<String> tagNames) {
        if (tagNames == null || tagNames.isEmpty()) {
            return Set.of();
        }
        Set<String> names = tagNames.stream()
                .map(s -> s.trim().toLowerCase())
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (names.isEmpty()) {
            return Set.of();
        }
        Map<String, Tag> byName = tags.findByNameIn(names).stream()
                .collect(Collectors.toMap(Tag::getName, Function.identity()));
        Set<Tag> result = new LinkedHashSet<>();
        for (String name : names) {
            Tag tag = byName.get(name);
            if (tag == null) {
                tag = tags.save(new Tag(name, null));
            }
            result.add(tag);
        }
        return result;
    }

    private void fetchExternalReference(int externalItemId) {
        try {
            ResponseEntity<String> response = restClient.get()
                    .uri(outboundBaseUrl, externalItemId)
                    .retrieve()
                    .toEntity(String.class);
            log.info("Outbound API responded with status {}", response.getStatusCode());
        } catch (Exception ex) {
            log.warn("Outbound API call failed: {}", ex.getMessage());
        }
    }


}