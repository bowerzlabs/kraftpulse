package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CommentDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Comment;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Todo;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.ResourceNotFoundException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.mapper.TodoMapper;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.CommentRepository;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.TodoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository comments;
    private final TodoRepository todos;

    public CommentService(CommentRepository comments, TodoRepository todos) {
        this.comments = comments;
        this.todos = todos;
    }

    public List<CommentDtos.CommentResponse> list(Long todoId) {
        if (!todos.existsById(todoId)) {
            throw new ResourceNotFoundException("Todo", todoId);
        }
        return comments.findByTodoIdOrderByCreatedAtDesc(todoId).stream().map(TodoMapper::toComment).toList();
    }

    @Transactional
    public CommentDtos.CommentResponse add(Long todoId, CommentDtos.CommentRequest request) {
        Todo todo = todos.findById(todoId).orElseThrow(() -> new ResourceNotFoundException("Todo", todoId));
        Comment saved = comments.save(new Comment(todo, request.author().trim(), request.content().trim()));
        return TodoMapper.toComment(saved);
    }

    @Transactional
    public void delete(Long todoId, Long commentId) {
        Comment comment = comments.findByIdAndTodoId(commentId, todoId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", commentId));
        comments.delete(comment);
    }
}