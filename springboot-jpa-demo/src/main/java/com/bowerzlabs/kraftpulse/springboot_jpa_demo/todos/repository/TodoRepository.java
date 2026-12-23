package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Todo;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TodoRepository extends JpaRepository<Todo, Long>, JpaSpecificationExecutor<Todo> {

    // ---- Specification search: category is fetched, tags stay lazy (intentional N+1 on tags) ----
    @Override
    @EntityGraph(attributePaths = "category")
    Page<Todo> findAll(Specification<Todo> spec, Pageable pageable);

    // ---- Entity graph: one query for the whole aggregate ----
    @EntityGraph(attributePaths = {"category", "tags", "comments"})
    Optional<Todo> findWithAllById(Long id);

    // ---- Derived queries ----
    Page<Todo> findByStatus(TodoStatus status, Pageable pageable);

    List<Todo> findByTitleContainingIgnoreCase(String title);

    List<Todo> findTop5ByStatusNotOrderByCreatedAtDesc(TodoStatus status);

    @EntityGraph(attributePaths = "category")
    List<Todo> findByDueDateBeforeAndStatusNotIn(LocalDate date, Collection<TodoStatus> statuses);

    List<Todo> findByStatusAndUpdatedAtBefore(TodoStatus status, Instant before);

    boolean existsByCategoryId(Long categoryId);

    // ---- JPQL aggregates with interface projections ----
    @Query("select t.status as status, count(t) as total from Todo t group by t.status")
    List<StatusCount> countGroupedByStatus();

    @Query("select t.priority as priority, count(t) as total from Todo t group by t.priority")
    List<PriorityCount> countGroupedByPriority();

    // ---- Join fetch (collection) ----
    @Query("select distinct t from Todo t left join fetch t.comments where t.id in :ids order by t.id")
    List<Todo> findAllWithCommentsByIdIn(@Param("ids") Collection<Long> ids);

    @Query("select count(t) from Todo t join t.tags g where g.id = :tagId")
    long countUsageOfTag(@Param("tagId") Long tagId);

    // ---- Native query ----
    @Query(value = "select count(*) from todos where due_date < current_date and status not in ('DONE', 'ARCHIVED')",
            nativeQuery = true)
    long countOverdueNative();

    // ---- Deliberately heavy: implicit cross join (every pair of todos with the same priority) ----
    @Query("select count(a) from Todo a, Todo b where a.priority = b.priority")
    long countPriorityPairs();

    // ---- Bulk update (bypasses entity callbacks, so updatedAt is set explicitly) ----
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Todo t
            set t.status = :status, t.completedAt = :completedAt, t.updatedAt = :now
            where t.id in :ids
            """)
    int updateStatusByIds(@Param("ids") Collection<Long> ids,
                          @Param("status") TodoStatus status,
                          @Param("completedAt") Instant completedAt,
                          @Param("now") Instant now);

    interface StatusCount {
        TodoStatus getStatus();

        Long getTotal();
    }

    interface PriorityCount {
        Priority getPriority();

        Long getTotal();
    }
}