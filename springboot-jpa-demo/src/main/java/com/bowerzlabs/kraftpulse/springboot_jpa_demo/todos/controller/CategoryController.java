package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.controller;
 

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
 
import java.net.URI;
import java.util.List;
 
@RestController
@RequestMapping("/api/categories")
public class CategoryController {
 
    private final CategoryService categories;
 
    public CategoryController(CategoryService categories) {
        this.categories = categories;
    }
 
    @GetMapping
    public List<CategoryDtos.CategoryResponse> list() {
        return categories.list();
    }
 
    @GetMapping("/{id}")
    public CategoryDtos.CategoryResponse get(@PathVariable Long id) {
        return categories.get(id);
    }
 
    @PostMapping
    public ResponseEntity<CategoryDtos.CategoryResponse> create(@Valid @RequestBody CategoryDtos.CategoryRequest request) {
        CategoryDtos.CategoryResponse created = categories.create(request);
        return ResponseEntity.created(URI.create("/api/categories/" + created.id())).body(created);
    }
 
    @PutMapping("/{id}")
    public CategoryDtos.CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryDtos.CategoryRequest request) {
        return categories.update(id, request);
    }
 
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        categories.delete(id);
        return ResponseEntity.noContent().build();
    }
}
 