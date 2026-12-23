package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    List<Comment> findByTodoIdOrderByCreatedAtDesc(Long todoId);

    Optional<Comment> findByIdAndTodoId(Long id, Long todoId);

    long countByTodoId(Long todoId);

    /** Grouped aggregate with an interface projection (one query for many todos). */
    @Query("""
            select c.todo.id as todoId, count(c) as total
            from Comment c
            where c.todo.id in :ids
            group by c.todo.id
            """)
    List<CommentCountView> countGroupedByTodo(@Param("ids") Collection<Long> ids);

    interface CommentCountView {
        Long getTodoId();

        Long getTotal();
    }
}