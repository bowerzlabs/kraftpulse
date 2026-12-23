package com.bowerzlabs.kraftpulse.springboot_jpa_demo;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.StatsDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.TodoDtos;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.TodoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.ArrayList;
import java.util.List;

@Controller
public class DashboardPageController {

    private static final int LIST_SIZE = 6;

    /** One slice of the status bar. */
    public record Segment(TodoStatus status, long count, int percent) {
    }

    private final TodoService todos;

    public DashboardPageController(TodoService todos) {
        this.todos = todos;
    }

    @GetMapping("/")
    public String index(Model model) {
        StatsDtos.TodoStatsResponse stats = todos.stats();
        List<TodoDtos.TodoSummaryResponse> overdue = todos.overdue().stream().limit(LIST_SIZE).toList();
        List<TodoDtos.TodoSummaryResponse> recent = todos.recent();

        List<Segment> segments = new ArrayList<>();
        for (TodoStatus status : TodoStatus.values()) {
            long count = stats.byStatus().getOrDefault(status, 0L);
            int percent = stats.total() == 0 ? 0 : (int) Math.round(count * 100.0 / stats.total());
            segments.add(new Segment(status, count, percent));
        }

        model.addAttribute("stats", stats);
        model.addAttribute("segments", segments);
        model.addAttribute("overdue", overdue);
        model.addAttribute("recent", recent);
        return "pages/index";
    }
}