package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class CommentDtos {

    private CommentDtos() {
    }

    public record CommentRequest(
            @NotBlank @Size(max = 100) String author,
            @NotBlank @Size(max = 1000) String content
    ) {
    }

    public record CommentResponse(Long id, String author, String content, Instant createdAt) {
    }
}