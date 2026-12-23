package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TagDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Tag;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.DuplicateResourceException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.ResourceNotFoundException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.mapper.TodoMapper;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.TagRepository;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.TodoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class TagService {

    private final TagRepository tags;
    private final TodoRepository todos;

    public TagService(TagRepository tags, TodoRepository todos) {
        this.tags = tags;
        this.todos = todos;
    }

    public List<TagDtos.TagResponse> list() {
        return tags.findAllByOrderByNameAsc().stream().map(TodoMapper::toTag).toList();
    }

    @Transactional
    public TagDtos.TagResponse create(TagDtos.TagRequest request) {
        String name = request.name().trim().toLowerCase();
        if (tags.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Tag already exists: " + name);
        }
        return TodoMapper.toTag(tags.save(new Tag(name, request.color())));
    }

    @Transactional
    public void delete(Long id) {
        Tag tag = tags.findById(id).orElseThrow(() -> new ResourceNotFoundException("Tag", id));
        if (todos.countUsageOfTag(id) > 0) {
            throw new DuplicateResourceException("Tag is still used by todos: " + id);
        }
        tags.delete(tag);
    }
}