package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.mapper;



import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CommentDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TagDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Category;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Comment;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Tag;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Todo;

import java.util.List;

/**
 * Entity to DTO mapping. Must be called inside a transaction because it
 * touches lazy associations (open-in-view is expected to be off).
 */
public final class TodoMapper {

    private TodoMapper() {
    }

    public static TodoDtos.TodoSummaryResponse toSummary(Todo t) {
        return new TodoDtos.TodoSummaryResponse(
                t.getId(),
                t.getTitle(),
                t.getStatus(),
                t.getPriority(),
                t.getDueDate(),
                t.getCategory() == null ? null : t.getCategory().getName(),
                tagNames(t));
    }

    public static TodoDtos.TodoResponse toResponse(Todo t) {
        return new TodoDtos.TodoResponse(
                t.getId(),
                t.getTitle(),
                t.getDescription(),
                t.getStatus(),
                t.getPriority(),
                t.getDueDate(),
                t.getCompletedAt(),
                toCategory(t.getCategory()),
                tagNames(t),
                t.getComments().stream().map(TodoMapper::toComment).toList(),
                t.getCreatedAt(),
                t.getUpdatedAt());
    }

    public static CategoryDtos.CategoryResponse toCategory(Category c) {
        return c == null ? null : new CategoryDtos.CategoryResponse(c.getId(), c.getName(), c.getDescription());
    }

    public static TagDtos.TagResponse toTag(Tag t) {
        return new TagDtos.TagResponse(t.getId(), t.getName(), t.getColor());
    }

    public static CommentDtos.CommentResponse toComment(Comment c) {
        return new CommentDtos.CommentResponse(c.getId(), c.getAuthor(), c.getContent(), c.getCreatedAt());
    }

    private static List<String> tagNames(Todo t) {
        return t.getTags().stream().map(Tag::getName).sorted().toList();
    }
}