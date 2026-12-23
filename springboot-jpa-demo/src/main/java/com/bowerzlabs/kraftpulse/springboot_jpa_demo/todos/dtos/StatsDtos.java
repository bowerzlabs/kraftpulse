package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos;



import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus;

import java.util.List;
import java.util.Map;

public final class StatsDtos {

    private StatsDtos() {
    }

    public record TodoStatsResponse(
            long total,
            long overdue,
            Map<TodoStatus, Long> byStatus,
            Map<Priority, Long> byPriority,
            List<CategoryProgress> byCategory
    ) {
    }

    public record TodoCommentCount(Long todoId, String title, long commentCount) {
    }

    /** Result of the query-pattern demo endpoints. */
    public record QueryDemoResponse(
            String strategy,
            int rows,
            long elapsedMs,
            List<TodoCommentCount> data
    ) {
    }

    public record SlowQueryResponse(String strategy, long result, long elapsedMs) {
    }
}