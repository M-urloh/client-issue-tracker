package com.example.clienttracker.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Issue {
    public enum Type {
        CHANGE_REQUEST, INCIDENT, CVE_TASK
    }

    public enum Priority {
        LOW, MEDIUM, HIGH
    }

    public enum Status {
        OPEN, IN_DEVELOPMENT, IN_TESTING, COMPLETED
    }

    public record StatusChange(Status previousStatus, Status newStatus,
            LocalDateTime changedAt, String note) {
    }

    private final List<StatusChange> statusHistory = new ArrayList<>();

    private final long id;
    private final Project project;
    private final Type type;
    private final String title;
    private final String description;
    private final Priority priority;
    private final String assignee;
    private final LocalDate deadline;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Status status;

    public Issue(long id, Project project, String title, String description,
            Priority priority, String assignee, LocalDate deadline) {
        this.id = id;
        this.project = project;
        this.type = Type.CHANGE_REQUEST;
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.assignee = assignee;
        this.deadline = deadline;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
        this.status = Status.OPEN;
        statusHistory.add(new StatusChange(null, this.status, this.createdAt, null));
    }

    public List<StatusChange> getStatusHistory() {
        return List.copyOf(statusHistory);
    }

    public void recordStatusChange(Status newStatus, String note) {
        LocalDateTime changedAt = LocalDateTime.now();
        statusHistory.add(new StatusChange(this.status, newStatus, changedAt, note));
        this.status = newStatus;
        this.updatedAt = changedAt;
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public Type getType() {
        return type;
    }

    public Project getProject() {
        return project;
    }

    public String getDescription() {
        return description;
    }

    public Priority getPriority() {
        return priority;
    }

    public String getAssignee() {
        return assignee;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Status getStatus() {
        return status;
    }

}