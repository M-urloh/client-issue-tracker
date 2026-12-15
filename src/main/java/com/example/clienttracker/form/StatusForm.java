package com.example.clienttracker.form;

import com.example.clienttracker.model.Issue;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record StatusForm(
        @NotNull(message = "Choose the next status.") Issue.Status newStatus,
        String note,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime restoredAt,
        String assignee,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadline) {
}
