package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.service;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.*;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.CategoryRepository;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.CommentRepository;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.TagRepository;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository.TodoRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Generates and clears sample data so queries have something to work on. */
@Service
public class DemoDataService {

    private static final List<String> CATEGORIES = List.of("Work", "Personal", "Health", "Learning", "Finance");
    private static final List<String> TAGS =
            List.of("urgent", "backend", "frontend", "bug", "feature", "home", "reading", "planning");
    private static final List<String> VERBS =
            List.of("Review", "Write", "Fix", "Plan", "Call", "Refactor", "Deploy", "Research", "Clean", "Update");
    private static final List<String> NOUNS =
            List.of("report", "pipeline", "invoice", "schema", "budget", "dashboard", "backlog", "contract", "notes", "tests");
    private static final List<String> AUTHORS = List.of("alice", "bob", "carol", "dave");

    private final TodoRepository todos;
    private final CategoryRepository categories;
    private final TagRepository tags;
    private final CommentRepository comments;
    private final EntityManager em;

    public DemoDataService(TodoRepository todos, CategoryRepository categories, TagRepository tags,
                           CommentRepository comments, EntityManager em) {
        this.todos = todos;
        this.categories = categories;
        this.tags = tags;
        this.comments = comments;
        this.em = em;
    }

    @Transactional
    public Map<String, Integer> seed(int count) {
        Random rnd = new Random();

        List<Category> cats = new ArrayList<>();
        for (String name : CATEGORIES) {
            cats.add(categories.findByNameIgnoreCase(name)
                    .orElseGet(() -> categories.save(new Category(name, name + " tasks"))));
        }
        List<Tag> tagList = new ArrayList<>();
        for (String name : TAGS) {
            tagList.add(tags.findByNameIgnoreCase(name).orElseGet(() -> tags.save(new Tag(name, null))));
        }

        int commentTotal = 0;
        List<Todo> batch = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            Todo todo = new Todo();
            todo.setTitle(pick(VERBS, rnd) + " " + pick(NOUNS, rnd) + " #" + i);
            todo.setDescription("Sample task generated for query testing.");
            todo.setPriority(Priority.values()[rnd.nextInt(Priority.values().length)]);
            todo.setDueDate(LocalDate.now().plusDays(rnd.nextInt(51) - 20));
            todo.setCategory(cats.get(rnd.nextInt(cats.size())));
            todo.changeStatus(randomStatus(rnd));

            int tagCount = rnd.nextInt(4);
            for (int t = 0; t < tagCount; t++) {
                todo.getTags().add(tagList.get(rnd.nextInt(tagList.size())));
            }
            int commentCount = rnd.nextInt(5);
            for (int c = 0; c < commentCount; c++) {
                todo.addComment(new Comment(todo, pick(AUTHORS, rnd), "Comment " + (c + 1) + " on task " + i));
            }
            commentTotal += commentCount;
            batch.add(todo);
        }
        todos.saveAll(batch);

        Map<String, Integer> result = new LinkedHashMap<>();
        result.put("categories", cats.size());
        result.put("tags", tagList.size());
        result.put("todos", count);
        result.put("comments", commentTotal);
        return result;
    }

    @Transactional
    public void reset() {
        em.createNativeQuery("delete from todo_tags").executeUpdate();
        comments.deleteAllInBatch();
        todos.deleteAllInBatch();
        tags.deleteAllInBatch();
        categories.deleteAllInBatch();
    }

    private static <T> T pick(List<T> list, Random rnd) {
        return list.get(rnd.nextInt(list.size()));
    }

    private static TodoStatus randomStatus(Random rnd) {
        int n = rnd.nextInt(100);
        if (n < 40) return TodoStatus.OPEN;
        if (n < 65) return TodoStatus.IN_PROGRESS;
        if (n < 90) return TodoStatus.DONE;
        return TodoStatus.ARCHIVED;
    }
}