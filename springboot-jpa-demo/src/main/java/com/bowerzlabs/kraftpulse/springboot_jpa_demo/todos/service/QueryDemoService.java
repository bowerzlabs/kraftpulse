package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.StatsDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Todo;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.CommentRepository;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.TodoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The same result produced three ways, so a query tracer can show the difference:
 * N+1 lazy loading, join fetch, and a grouped aggregate.
 */
@Service
@Transactional(readOnly = true)
public class QueryDemoService {

    private final TodoRepository todos;
    private final CommentRepository comments;

    public QueryDemoService(TodoRepository todos, CommentRepository comments) {
        this.todos = todos;
        this.comments = comments;
    }

    /** 1 query for the page + 1 query per todo to load its comments. */
    public StatsDtos.QueryDemoResponse nPlusOne(int limit) {
        long start = System.nanoTime();
        List<Todo> page = todos.findAll(PageRequest.of(0, limit, Sort.by("id"))).getContent();
        List<StatsDtos.TodoCommentCount> data = page.stream()
                .map(t -> new StatsDtos.TodoCommentCount(t.getId(), t.getTitle(), t.getComments().size()))
                .toList();
        return response("N+1: lazy comments loaded per todo", data, start);
    }

    /** 1 query for ids + 1 query with a join fetch. */
    public StatsDtos.QueryDemoResponse joinFetch(int limit) {
        long start = System.nanoTime();
        List<Long> ids = todos.findAll(PageRequest.of(0, limit, Sort.by("id")))
                .map(Todo::getId).getContent();
        List<StatsDtos.TodoCommentCount> data = ids.isEmpty() ? List.of()
                : todos.findAllWithCommentsByIdIn(ids).stream()
                .map(t -> new StatsDtos.TodoCommentCount(t.getId(), t.getTitle(), t.getComments().size()))
                .toList();
        return response("Join fetch: comments loaded in one query", data, start);
    }

    /** 1 query for the page + 1 grouped COUNT query. */
    public StatsDtos.QueryDemoResponse aggregate(int limit) {
        long start = System.nanoTime();
        List<Todo> page = todos.findAll(PageRequest.of(0, limit, Sort.by("id"))).getContent();
        List<Long> ids = page.stream().map(Todo::getId).toList();
        Map<Long, Long> counts = ids.isEmpty() ? Map.of()
                : comments.countGroupedByTodo(ids).stream()
                .collect(Collectors.toMap(
                        CommentRepository.CommentCountView::getTodoId,
                        CommentRepository.CommentCountView::getTotal));
        List<StatsDtos.TodoCommentCount> data = page.stream()
                .map(t -> new StatsDtos.TodoCommentCount(t.getId(), t.getTitle(), counts.getOrDefault(t.getId(), 0L)))
                .toList();
        return response("Aggregate: grouped COUNT, no collections loaded", data, start);
    }

    /** A deliberately slow query: an implicit cross join that grows quadratically with the data. */
    public StatsDtos.SlowQueryResponse slowCrossJoin() {
        long start = System.nanoTime();
        long pairs = todos.countPriorityPairs();
        return new StatsDtos.SlowQueryResponse("Cross join on priority", pairs, elapsedMs(start));
    }

    private StatsDtos.QueryDemoResponse response(String strategy, List<StatsDtos.TodoCommentCount> data, long start) {
        return new StatsDtos.QueryDemoResponse(strategy, data.size(), elapsedMs(start), data);
    }

    private long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}