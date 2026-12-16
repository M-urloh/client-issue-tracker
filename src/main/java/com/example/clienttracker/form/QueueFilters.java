package com.example.clienttracker.form;

import com.example.clienttracker.model.Issue;
import jakarta.validation.constraints.Positive;

public record QueueFilters(
        Issue.Type type,
        @Positive(message = "Choose a project from the list.") Long projectId,
        Issue.Status status,
        String assignee) {
}
