package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.controller;


import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.PageResponse;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.exception.ResourceNotFoundException;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.CategoryService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.CommentService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.TagService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.TodoService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form.CommentForm;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form.TodoForm;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/todos")
public class TodoPageController {

    private static final int MAX_TAGS = 10;
    private static final int MAX_TAG_LENGTH = 50;

    private final TodoService todos;
    private final CategoryService categories;
    private final TagService tags;
    private final CommentService comments;

    public TodoPageController(TodoService todos, CategoryService categories, TagService tags, CommentService comments) {
        this.todos = todos;
        this.categories = categories;
        this.tags = tags;
        this.comments = comments;
    }


    // ------------------------------------------------------------------ list

    /** GET /todos?status=OPEN&tag=bug&q=report&sort=dueDate,asc&page=1&size=15 */
    @GetMapping
    public String list(TodoDtos.TodoFilter filter,
                       BindingResult filterErrors,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "15") int size,
                       @RequestParam(defaultValue = Sorts.DEFAULT) String sort,
                       Model model) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 5), 100);
        String safeSort = Sorts.normalise(sort);

        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sorts.parse(safeSort)));
        PageResponse<TodoDtos.TodoSummaryResponse> result = todos.search(filter, pageable);

        model.addAttribute("page", result);
        model.addAttribute("filter", filter);
        model.addAttribute("categories", categories.list());
        model.addAttribute("tags", tags.list());
        model.addAttribute("links", ListLinks.of("/todos", filter, safeSort, safeSize, safePage));
        return "pages/todos/index";
    }

    // ---------------------------------------------------------------- create

    @GetMapping("/new")
    public String newForm(Model model) {
        showForm(model, TodoForm.empty(), Map.of(), "New task", "/todos", "Create task", null);
        return "pages/todos/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") TodoForm form,
                         BindingResult binding,
                         Model model,
                         RedirectAttributes redirect) {
        checkTags(form, binding);
        if (!binding.hasErrors()) {
            try {
                TodoDtos.TodoResponse created = todos.create(form.toCreateRequest());
                Flash.success(redirect, "Task created.");
                return "redirect:/todos/" + created.id();
            } catch (ResourceNotFoundException e) {
                binding.rejectValue("categoryId", "missing", "That category no longer exists. Choose another.");
            }
        }
        showForm(model, form, FormErrors.of(binding), "New task", "/todos", "Create task", null);
        return "pages/todos/form";
    }

    // ------------------------------------------------------------------ edit

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        showForm(model, TodoForm.from(todos.get(id)), Map.of(), "Edit task", "/todos/" + id, "Save changes", id);
        return "pages/todos/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("form") TodoForm form,
                         BindingResult binding,
                         Model model,
                         RedirectAttributes redirect) {
        checkTags(form, binding);
        if (!binding.hasErrors()) {
            try {
                todos.update(id, form.toUpdateRequest());
                Flash.success(redirect, "Changes saved.");
                return "redirect:/todos/" + id;
            } catch (ResourceNotFoundException e) {
                if (e.getMessage() != null && e.getMessage().startsWith("Category")) {
                    binding.rejectValue("categoryId", "missing", "That category no longer exists. Choose another.");
                } else {
                    throw e;
                }
            }
        }
        showForm(model, form, FormErrors.of(binding), "Edit task", "/todos/" + id, "Save changes", id);
        return "pages/todos/form";
    }

    // ---------------------------------------------------------------- detail

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("todo", todos.get(id));
        model.addAttribute("commentForm", new CommentForm());
        model.addAttribute("commentErrors", Map.of());
        return "pages/todos/details";
    }

    // --------------------------------------------------------------- actions

    @PostMapping("/{id}/status")
    public String changeStatus(@PathVariable Long id,
                               @RequestParam TodoStatus status,
                               @RequestParam(required = false) String returnTo,
                               RedirectAttributes redirect) {
        todos.changeStatus(id, status);
        Flash.success(redirect, switch (status) {
            case DONE -> "Marked as done.";
            case IN_PROGRESS -> "Work started.";
            case ARCHIVED -> "Task archived.";
            case OPEN -> "Task reopened.";
        });
        return Redirects.to(returnTo, "/todos/" + id);
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        todos.delete(id);
        Flash.success(redirect, "Task deleted.");
        return "redirect:/todos";
    }

    @PostMapping("/bulk-complete")
    public String bulkComplete(@RequestParam(name = "ids", required = false) List<Long> ids,
                               @RequestParam(required = false) String returnTo,
                               RedirectAttributes redirect) {
        if (ids == null || ids.isEmpty()) {
            Flash.error(redirect, "Select at least one task first.");
        } else {
            int updated = todos.completeAll(ids);
            Flash.success(redirect, updated == 1 ? "1 task marked as done." : updated + " tasks marked as done.");
        }
        return Redirects.to(returnTo, "/todos");
    }

    // -------------------------------------------------------------- comments

    @PostMapping("/{id}/comments")
    public String addComment(@PathVariable Long id,
                             @Valid @ModelAttribute("commentForm") CommentForm commentForm,
                             BindingResult binding,
                             Model model,
                             RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            model.addAttribute("todo", todos.get(id));
            model.addAttribute("commentErrors", FormErrors.of(binding));
            return "todos/todosShow";
        }
        comments.add(id, commentForm.toRequest());
        Flash.success(redirect, "Comment added.");
        return "redirect:/todos/" + id + "#comments";
    }

    @PostMapping("/{id}/comments/{commentId}/delete")
    public String deleteComment(@PathVariable Long id, @PathVariable Long commentId, RedirectAttributes redirect) {
        comments.delete(id, commentId);
        Flash.success(redirect, "Comment deleted.");
        return "redirect:/todos/" + id + "#comments";
    }

    // --------------------------------------------------------------- helpers

    private void showForm(Model model, TodoForm form, Map<String, String> errors,
                          String heading, String action, String submitLabel, Long todoId) {
        model.addAttribute("form", form);
        model.addAttribute("errors", errors);
        model.addAttribute("categories", categories.list());
        model.addAttribute("tags", tags.list());
        model.addAttribute("heading", heading);
        model.addAttribute("action", action);
        model.addAttribute("submitLabel", submitLabel);
        model.addAttribute("todoId", todoId);
    }

    private void checkTags(TodoForm form, BindingResult binding) {
        var tagSet = form.tagSet();
        if (tagSet.size() > MAX_TAGS) {
            binding.rejectValue("tags", "tooMany", "Use " + MAX_TAGS + " tags or fewer.");
        } else if (tagSet.stream().anyMatch(t -> t.length() > MAX_TAG_LENGTH)) {
            binding.rejectValue("tags", "tooLong", "Keep each tag to " + MAX_TAG_LENGTH + " characters or fewer.");
        }
    }
}