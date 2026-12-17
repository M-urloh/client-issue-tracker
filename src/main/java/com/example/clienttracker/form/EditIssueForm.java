package com.example.clienttracker.form;

import com.example.clienttracker.model.Issue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record EditIssueForm(
        @NotBlank(message = "Enter a title.") @Size(max = 255) String title,
        @NotBlank(message = "Enter a description.") String description,
        @NotNull(message = "Choose a priority.") Issue.Priority priority,
        String assignee,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadline,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime incidentStart,
        String impactSummary,
        @Size(max = 255) String affectedVersion,
        String advisoryLink) {

    public static EditIssueForm from(Issue issue) {
        Issue.CveDetails cve = issue.getCveDetails();
        return new EditIssueForm(issue.getTitle(), issue.getDescription(), issue.getPriority(),
                issue.getAssignee(), issue.getDeadline(), issue.getIncidentStart(), issue.getImpactSummary(),
                cve == null ? null : cve.affectedVersion(), cve == null ? null : cve.advisoryLink());
    }
}
