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
        OPEN, IN_DEVELOPMENT, IN_TESTING, COMPLETED,
        REGISTERED, INVESTIGATING, RESOLVED,
        ASSESSED, IN_PROGRESS
    }

    public record StatusChange(Status previousStatus, Status newStatus,
            LocalDateTime changedAt, String note,
            LocalDateTime restoredAt) {
    }

    private final List<StatusChange> statusHistory = new ArrayList<>();

    private final long id;
    private final Project project;
    private final Type type;
    private final String title;
    private final String description;
    private final Priority priority;
    private String assignee;
    private LocalDate deadline;
    private final LocalDateTime incidentStart;
    private LocalDateTime restoredAt;
    private final String impactSummary;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Status status;

    public Issue(long id, Project project, String title, String description,
            Priority priority, String assignee, LocalDate deadline) {
        this(id, project, Type.CHANGE_REQUEST, Status.OPEN, title, description,
                priority, assignee, deadline, null, null, null);
    }

    public static Issue createIncident(long id, Project project, String title,
            String description, Priority priority, String assignee,
            LocalDateTime incidentStart, String impactSummary) {
        return new Issue(id, project, Type.INCIDENT, Status.REGISTERED, title, description,
                priority, assignee, null, incidentStart, impactSummary, null);
    }

    public static Issue createCveTask(long id, Project project, String title,
            String description, Priority priority,
            String assignee, CveDetails cveDetails) {
        return new Issue(id, project, Type.CVE_TASK, Status.REGISTERED, title,
                description, priority, assignee, null, null, null, cveDetails);
    }

    public CveDetails getCveDetails() {
        return cveDetails;
    }

    private Issue(long id, Project project, Type type, Status initialStatus,
            String title, String description, Priority priority, String assignee,
            LocalDate deadline, LocalDateTime incidentStart, String impactSummary, CveDetails cveDetails) {
        this.id = id;
        this.project = project;
        this.type = type;
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.assignee = assignee;
        this.deadline = deadline;
        this.incidentStart = incidentStart;
        this.impactSummary = impactSummary;
        this.cveDetails = cveDetails;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
        this.status = initialStatus;
        statusHistory.add(new StatusChange(null, initialStatus, this.createdAt, null, null));
    }

    public List<StatusChange> getStatusHistory() {
        return List.copyOf(statusHistory);
    }

    public void recordStatusChange(Status newStatus, String note) {
        recordStatusChange(newStatus, note, null);
    }

    public void recordStatusChange(Status newStatus, String note,
            LocalDateTime restoredAt) {
        LocalDateTime changedAt = LocalDateTime.now();

        statusHistory.add(new StatusChange(this.status, newStatus, changedAt,
                note, restoredAt));

        this.status = newStatus;
        this.updatedAt = changedAt;
        this.restoredAt = restoredAt;
    }

    public record CveDetails(String cveId, String component, String affectedVersion,
            String advisoryLink) {
    }

    private final CveDetails cveDetails;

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

    public void setAssessmentDetails(String assignee, LocalDate deadline) {
        this.assignee = assignee;
        this.deadline = deadline;
    }

    public LocalDateTime getIncidentStart() {
        return incidentStart;
    }

    public LocalDateTime getRestoredAt() {
        return restoredAt;
    }

    public String getImpactSummary() {
        return impactSummary;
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