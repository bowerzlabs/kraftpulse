package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Category;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.DuplicateResourceException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.ResourceNotFoundException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.mapper.TodoMapper;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.CategoryRepository;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.TodoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categories;
    private final TodoRepository todos;

    public CategoryService(CategoryRepository categories, TodoRepository todos) {
        this.categories = categories;
        this.todos = todos;
    }

    public List<CategoryDtos.CategoryResponse> list() {
        return categories.findAllByOrderByNameAsc().stream().map(TodoMapper::toCategory).toList();
    }

    public CategoryDtos.CategoryResponse get(Long id) {
        return TodoMapper.toCategory(find(id));
    }

    @Transactional
    public CategoryDtos.CategoryResponse create(CategoryDtos.CategoryRequest request) {
        String name = request.name().trim();
        if (categories.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Category already exists: " + name);
        }
        return TodoMapper.toCategory(categories.save(new Category(name, request.description())));
    }

    @Transactional
    public CategoryDtos.CategoryResponse update(Long id, CategoryDtos.CategoryRequest request) {
        Category category = find(id);
        String name = request.name().trim();
        categories.findByNameIgnoreCase(name)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new DuplicateResourceException("Category already exists: " + name);
                });
        category.setName(name);
        category.setDescription(request.description());
        return TodoMapper.toCategory(category);
    }

    @Transactional
    public void delete(Long id) {
        Category category = find(id);
        if (todos.existsByCategoryId(id)) {
            throw new DuplicateResourceException("Category still has todos: " + id);
        }
        categories.delete(category);
    }

    private Category find(Long id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Category", id));
    }
}