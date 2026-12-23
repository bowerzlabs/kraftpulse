package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.controller;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryProgress;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.DuplicateResourceException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.ResourceNotFoundException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.CategoryService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.TodoService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form.CategoryForm;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Flash;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.FormErrors;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/categories")
public class CategoryPageController {

    private final CategoryService categories;
    private final TodoService todos;

    public CategoryPageController(CategoryService categories, TodoService todos) {
        this.categories = categories;
        this.todos = todos;
    }

    @GetMapping
    public String index(Model model) {
        show(model, new CategoryForm(), Map.of());
        System.out.println("categories index page");
        return "pages/categories/index";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") CategoryForm form,
                         BindingResult binding,
                         Model model,
                         RedirectAttributes redirect) {
        if (!binding.hasErrors()) {
            try {
                categories.create(form.toRequest());
                Flash.success(redirect, "Category added.");
                return "redirect:/categories";
            } catch (DuplicateResourceException e) {
                binding.rejectValue("name", "duplicate", "A category with that name already exists.");
            }
        }
        show(model, form, FormErrors.of(binding));
        return "pages/categories/index";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("form") CategoryForm form,
                         BindingResult binding,
                         RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            Flash.error(redirect, FormErrors.of(binding).values().iterator().next());
            return "redirect:/categories";
        }
        try {
            categories.update(id, form.toRequest());
            Flash.success(redirect, "Category saved.");
        } catch (DuplicateResourceException e) {
            Flash.error(redirect, "A category with that name already exists.");
        } catch (ResourceNotFoundException e) {
            Flash.error(redirect, "That category no longer exists.");
        }
        return "redirect:/categories";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            categories.delete(id);
            Flash.success(redirect, "Category deleted.");
        } catch (DuplicateResourceException e) {
            Flash.error(redirect, "This category still has tasks. Move or delete them first.");
        } catch (ResourceNotFoundException e) {
            Flash.error(redirect, "That category no longer exists.");
        }
        return "redirect:/categories";
    }

    private void show(Model model, CategoryForm form, Map<String, String> errors) {
        Map<String, CategoryProgress> progress = new LinkedHashMap<>();
        todos.stats().byCategory().forEach(p -> progress.put(p.category(), p));

        model.addAttribute("categories", categories.list());
        model.addAttribute("progress", progress);
        model.addAttribute("form", form);
        model.addAttribute("errors", errors);
    }
}