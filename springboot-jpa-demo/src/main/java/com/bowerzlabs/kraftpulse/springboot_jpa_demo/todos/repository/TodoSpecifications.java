package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Tag;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Todo;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/** Dynamic filtering through the Criteria API. */
public final class TodoSpecifications {

    private TodoSpecifications() {
    }

    public static Specification<Todo> from(TodoDtos.TodoFilter f) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (f.status() != null) {
                predicates.add(cb.equal(root.get("status"), f.status()));
            }
            if (f.priority() != null) {
                predicates.add(cb.equal(root.get("priority"), f.priority()));
            }
            if (f.categoryId() != null) {
                predicates.add(cb.equal(root.get("category").get("id"), f.categoryId()));
            }
            if (StringUtils.hasText(f.tag())) {
                Join<Todo, Tag> tags = root.join("tags", JoinType.INNER);
                predicates.add(cb.equal(cb.lower(tags.get("name")), f.tag().trim().toLowerCase()));
            }
            if (StringUtils.hasText(f.q())) {
                String like = "%" + f.q().trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("description")), like)));
            }
            if (f.dueBefore() != null) {
                predicates.add(cb.lessThan(root.get("dueDate"), f.dueBefore()));
            }
            if (f.dueAfter() != null) {
                predicates.add(cb.greaterThan(root.get("dueDate"), f.dueAfter()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}