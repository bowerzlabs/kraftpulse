package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.controller;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.DemoDataService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service.QueryDemoService;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support.Flash;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

/** The query lab: sample data plus the same result produced in different ways, for KraftPulse to observe. */
@Controller
@RequestMapping("/demo")
public class DemoPageController {

    private final QueryDemoService queries;
    private final DemoDataService data;

    public DemoPageController(QueryDemoService queries, DemoDataService data) {
        this.queries = queries;
        this.data = data;
    }

    @GetMapping
    public String index() {
        return "pages/demo/index";
    }

    @PostMapping("/seed")
    public String seed(@RequestParam(defaultValue = "100") int count, RedirectAttributes redirect) {
        Map<String, Integer> created = data.seed(clamp(count, 1, 2000));
        Flash.success(redirect, "Created " + created.get("todos") + " tasks with "
                + created.get("comments") + " comments.");
        return "redirect:/demo";
    }

    @PostMapping("/reset")
    public String reset(RedirectAttributes redirect) {
        data.reset();
        Flash.success(redirect, "All tasks, categories and tags deleted.");
        return "redirect:/demo";
    }

    @GetMapping("/run/n-plus-one")
    public String nPlusOne(@RequestParam(defaultValue = "50") int limit, Model model) {
        model.addAttribute("result", queries.nPlusOne(clamp(limit, 1, 200)));
        model.addAttribute("limit", clamp(limit, 1, 200));
        return "pages/demo/index";
    }

    @GetMapping("/run/join-fetch")
    public String joinFetch(@RequestParam(defaultValue = "50") int limit, Model model) {
        model.addAttribute("result", queries.joinFetch(clamp(limit, 1, 200)));
        model.addAttribute("limit", clamp(limit, 1, 200));
        return "pages/demo/index";
    }

    @GetMapping("/run/aggregate")
    public String aggregate(@RequestParam(defaultValue = "50") int limit, Model model) {
        model.addAttribute("result", queries.aggregate(clamp(limit, 1, 200)));
        model.addAttribute("limit", clamp(limit, 1, 200));
        return "pages/demo/index";
    }

    @GetMapping("/run/slow")
    public String slow(Model model) {
        model.addAttribute("slow", queries.slowCrossJoin());
        return "pages/demo/index";
    }

    private static int clamp(int value, int min, int max) {
        return Math.min(Math.max(value, min), max);
    }
}