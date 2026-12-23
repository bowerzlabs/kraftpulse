package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class TagDtos {

    private TagDtos() {
    }

    public record TagRequest(
            @NotBlank @Size(max = 50) String name,
            @Size(max = 20) String color
    ) {
    }

    public record TagResponse(Long id, String name, String color) {
    }
}