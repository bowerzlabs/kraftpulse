package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.controller;


import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TagDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.TagService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagService tags;

    public TagController(TagService tags) {
        this.tags = tags;
    }

    @GetMapping
    public List<TagDtos.TagResponse> list() {
        return tags.list();
    }

    @PostMapping
    public ResponseEntity<TagDtos.TagResponse> create(@Valid @RequestBody TagDtos.TagRequest request) {
        TagDtos.TagResponse created = tags.create(request);
        return ResponseEntity.created(URI.create("/api/tags/" + created.id())).body(created);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        tags.delete(id);
        return ResponseEntity.noContent().build();
    }
}