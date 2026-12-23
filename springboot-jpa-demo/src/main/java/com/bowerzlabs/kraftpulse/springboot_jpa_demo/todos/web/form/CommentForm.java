package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.form;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CommentDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CommentForm {

    @NotBlank(message = "Enter your name.")
    @Size(max = 100, message = "Keep the name to 100 characters or fewer.")
    private String author;

    @NotBlank(message = "Write a comment.")
    @Size(max = 1000, message = "Keep the comment to 1,000 characters or fewer.")
    private String content;

    public CommentDtos.CommentRequest toRequest() {
        return new CommentDtos.CommentRequest(author, content);
    }

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}