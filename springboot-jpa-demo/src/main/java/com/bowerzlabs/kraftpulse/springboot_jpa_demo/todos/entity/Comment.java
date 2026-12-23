package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "todo_comments", indexes = @Index(name = "idx_comments_todo", columnList = "todo_id"))
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "todo_id", nullable = false)
    private Todo todo;

    @Column(nullable = false, length = 100)
    private String author;

    @Column(nullable = false, length = 1000)
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Comment() {
    }

    public Comment(Todo todo, String author, String content) {
        this.todo = todo;
        this.author = author;
        this.content = content;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Todo getTodo() { return todo; }
    public String getAuthor() { return author; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
}