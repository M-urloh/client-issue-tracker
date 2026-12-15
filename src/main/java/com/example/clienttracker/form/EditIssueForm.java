package com.example.clienttracker.form;

import com.example.clienttracker.model.Issue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record EditIssueForm(
        @NotBlank(message = "Enter a title.") @Size(max = 255) String title,
        @NotBlank(message = "Enter a description.") String description,
        @NotNull(message = "Choose a priority.") Issue.Priority priority,
        String assignee,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadline) {

    public static EditIssueForm from(Issue issue) {
        return new EditIssueForm(issue.getTitle(), issue.getDescription(), issue.getPriority(),
                issue.getAssignee(), issue.getDeadline());
    }
}
