package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CategoryForm {

    @NotBlank(message = "Enter a name.")
    @Size(max = 100, message = "Keep the name to 100 characters or fewer.")
    private String name;

    @Size(max = 500, message = "Keep the description to 500 characters or fewer.")
    private String description;

    public CategoryDtos.CategoryRequest toRequest() {
        return new CategoryDtos.CategoryRequest(name, description == null || description.isBlank() ? null : description.trim());
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}