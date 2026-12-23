package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TagDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class TagForm {

    @NotBlank(message = "Enter a name.")
    @Size(max = 50, message = "Keep the name to 50 characters or fewer.")
    private String name;

    @Pattern(regexp = "^$|^#[0-9a-fA-F]{6}$", message = "Use a hex colour such as #2F5DA8, or leave it empty.")
    private String color;

    public TagDtos.TagRequest toRequest() {
        return new TagDtos.TagRequest(name, color == null || color.isBlank() ? null : color.trim());
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
}