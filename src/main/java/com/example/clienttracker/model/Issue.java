package com.example.clienttracker.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "issues", uniqueConstraints = @UniqueConstraint(
        name = "uk_issue_project_cve_component", columnNames = {"project_id", "cve_id", "component"}))
public class Issue {
    public enum Type {
        CHANGE_REQUEST("Change request"),
        INCIDENT("Incident"),
        CVE_TASK("CVE task");

        private final String label;

        Type(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum Priority {
        LOW("Low"),
        MEDIUM("Medium"),
        HIGH("High");

        private final String label;

        Priority(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum Status {
        OPEN("Open"),
        IN_DEVELOPMENT("In development"),
        IN_TESTING("In testing"),
        COMPLETED("Completed"),
        REGISTERED("Registered"),
        INVESTIGATING("Investigating"),
        RESOLVED("Resolved"),
        ASSESSED("Assessed"),
        IN_PROGRESS("In progress");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    @Embeddable
    public record StatusChange(
            @Enumerated(EnumType.STRING) Status previousStatus,
            @Enumerated(EnumType.STRING) @Column(nullable = false) Status newStatus,
            @Column(nullable = false) LocalDateTime changedAt,
            @Column(columnDefinition = "text") String note,
            LocalDateTime restoredAt) {
    }

    @Embeddable
    public record CveDetails(
            @Column(name = "cve_id", updatable = false) String cveId,
            @Column(columnDefinition = "varchar_ignorecase(255)", updatable = false) String component,
            String affectedVersion,
            @Column(columnDefinition = "text") String advisoryLink) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private Project project;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Type type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority;

    private String assignee;
    private LocalDate deadline;
    private LocalDateTime incidentStart;
    private LocalDateTime restoredAt;

    @Column(columnDefinition = "text")
    private String impactSummary;

    @Embedded
    private CveDetails cveDetails;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @ElementCollection
    @CollectionTable(name = "status_history", joinColumns = @JoinColumn(name = "issue_id"))
    @OrderColumn(name = "entry_index")
    private List<StatusChange> statusHistory = new ArrayList<>();

    protected Issue() {
    }

    public Issue(Project project, String title, String description,
            Priority priority, String assignee, LocalDate deadline) {
        this(project, Type.CHANGE_REQUEST, Status.OPEN, title, description,
                priority, assignee, deadline, null, null, null);
    }

    public static Issue createIncident(Project project, String title,
            String description, Priority priority, String assignee,
            LocalDateTime incidentStart, String impactSummary) {
        return new Issue(project, Type.INCIDENT, Status.REGISTERED, title, description,
                priority, assignee, null, incidentStart, impactSummary, null);
    }

    public static Issue createCveTask(Project project, String title,
            String description, Priority priority,
            String assignee, CveDetails cveDetails) {
        return new Issue(project, Type.CVE_TASK, Status.REGISTERED, title,
                description, priority, assignee, null, null, null, cveDetails);
    }

    public CveDetails getCveDetails() {
        return cveDetails;
    }

    private Issue(Project project, Type type, Status initialStatus,
            String title, String description, Priority priority, String assignee,
            LocalDate deadline, LocalDateTime incidentStart, String impactSummary, CveDetails cveDetails) {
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

    public void edit(String title, String description, Priority priority, String assignee, LocalDate deadline) {
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.assignee = assignee;
        this.deadline = deadline;
        this.updatedAt = LocalDateTime.now();
    }

    public void editIncidentDetails(LocalDateTime incidentStart, String impactSummary) {
        this.incidentStart = incidentStart;
        this.impactSummary = impactSummary;
    }

    public void editCveDetails(String affectedVersion, String advisoryLink) {
        this.cveDetails = new CveDetails(cveDetails.cveId(), cveDetails.component(), affectedVersion, advisoryLink);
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
