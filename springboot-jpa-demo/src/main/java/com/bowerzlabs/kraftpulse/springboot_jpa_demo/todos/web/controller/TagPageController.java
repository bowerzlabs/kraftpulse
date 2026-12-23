package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.controller;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.DuplicateResourceException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.ResourceNotFoundException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.TagService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form.TagForm;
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

import java.util.Map;

@Controller
@RequestMapping("/tags")
public class TagPageController {

    private final TagService tags;

    public TagPageController(TagService tags) {
        this.tags = tags;
    }

    @GetMapping
    public String index(Model model) {
        show(model, new TagForm(), Map.of());
        return "pages/tags/index";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") TagForm form,
                         BindingResult binding,
                         Model model,
                         RedirectAttributes redirect) {
        if (!binding.hasErrors()) {
            try {
                tags.create(form.toRequest());
                Flash.success(redirect, "Tag added.");
                return "redirect:/tags";
            } catch (DuplicateResourceException e) {
                binding.rejectValue("name", "duplicate", "A tag with that name already exists.");
            }
        }
        show(model, form, FormErrors.of(binding));
        return "pages/tags/index";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            tags.delete(id);
            Flash.success(redirect, "Tag deleted.");
        } catch (DuplicateResourceException e) {
            Flash.error(redirect, "Tasks still use this tag. Remove it from them first.");
        } catch (ResourceNotFoundException e) {
            Flash.error(redirect, "That tag no longer exists.");
        }
        return "redirect:/tags";
    }

    private void show(Model model, TagForm form, Map<String, String> errors) {
        model.addAttribute("tags", tags.list());
        model.addAttribute("form", form);
        model.addAttribute("errors", errors);
    }
}