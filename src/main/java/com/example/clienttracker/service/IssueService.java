package com.example.clienttracker.service;

import com.example.clienttracker.model.Issue;
import com.example.clienttracker.model.Project;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.Locale;

@Service
public class IssueService {
    private final ProjectService projectService;
    private final List<Issue> issues = new ArrayList<>();
    private final List<String> teamMembers = List.of("Anna", "Mark");
    private long nextId = 1;

    public IssueService(ProjectService projectService) {
        this.projectService = projectService;
    }

    public synchronized Issue addChangeRequest(long projectId, String title,
            String description, Issue.Priority priority, String assignee,
            LocalDate deadline) {
        Project project = projectService.requireActiveProject(projectId);
        String cleanTitle = requireText(title, "Enter a title.");
        String cleanDescription = requireText(description, "Enter a description.");
        String selectedAssignee = validatePriorityAndAssignee(priority, assignee);

        Issue issue = new Issue(nextId, project, cleanTitle, cleanDescription,
                priority, selectedAssignee, deadline);
        return saveNewIssue(issue);
    }

    public synchronized Issue addIncident(long projectId, String title,
            String description, Issue.Priority priority, String assignee,
            LocalDateTime incidentStart, String impactSummary) {
        Project project = projectService.requireActiveProject(projectId);
        String cleanTitle = requireText(title, "Enter a title.");
        String cleanDescription = requireText(description, "Enter a description.");
        String selectedAssignee = validatePriorityAndAssignee(priority, assignee);

        if (incidentStart == null) {
            throw new IllegalArgumentException("Enter the incident start time.");
        }
        String cleanImpact = requireText(impactSummary, "Describe how users were affected.");

        Issue issue = Issue.createIncident(nextId, project, cleanTitle, cleanDescription,
                priority, selectedAssignee, incidentStart, cleanImpact);
        return saveNewIssue(issue);
    }

    public synchronized Issue addCveTask(long projectId, String title,
            String description, Issue.Priority priority, String assignee,
            String cveId, String component, String affectedVersion, String advisoryLink) {
        Project project = projectService.requireActiveProject(projectId);
        String cleanTitle = requireText(title, "Enter a title.");
        String cleanDescription = requireText(description, "Enter a description.");
        String selectedAssignee = validatePriorityAndAssignee(priority, assignee);

        String cleanCveId = normalizeCveId(cveId);
        String cleanComponent = requireText(component, "Enter the component name.");
        String cleanVersion = requireText(affectedVersion, "Enter the affected version.");
        String cleanLink = advisoryLink == null || advisoryLink.isBlank()
                ? null
                : advisoryLink.strip();

        for (Issue existing : issues) {
            if (existing.getType() != Issue.Type.CVE_TASK
                    || existing.getProject().getId() != projectId) {
                continue;
            }

            Issue.CveDetails details = existing.getCveDetails();
            if (details.cveId().equals(cleanCveId)
                    && details.component().equalsIgnoreCase(cleanComponent)) {
                throw new IllegalArgumentException(
                        "This CVE is already registered for this project and component.");
            }
        }

        Issue.CveDetails details = new Issue.CveDetails(
                cleanCveId, cleanComponent, cleanVersion, cleanLink);
        Issue issue = Issue.createCveTask(nextId, project, cleanTitle,
                cleanDescription, priority, selectedAssignee, details);
        return saveNewIssue(issue);
    }

    private String requireText(String value, String errorMessage) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(errorMessage);
        }
        return value.strip();
    }

    private String normalizeCveId(String value) {
        String cveId = requireText(value, "Enter a CVE ID.")
                .toUpperCase(Locale.ROOT);

        if (!cveId.matches("CVE-[0-9]{4}-[0-9]{4,}")) {
            throw new IllegalArgumentException(
                    "Use the format CVE-YYYY-NNNN, with at least four digits at the end.");
        }

        return cveId;
    }

    private String validatePriorityAndAssignee(Issue.Priority priority, String assignee) {
        if (priority == null) {
            throw new IllegalArgumentException("Choose a priority.");
        }
        if (assignee == null || assignee.isBlank()) {
            return null;
        }

        String selectedAssignee = assignee.strip();
        if (!teamMembers.contains(selectedAssignee)) {
            throw new IllegalArgumentException("Choose a team member from the list.");
        }
        return selectedAssignee;
    }

    private Issue saveNewIssue(Issue issue) {
        issues.add(issue);
        nextId++;
        return issue;
    }

    public List<String> getTeamMembers() {
        return teamMembers;
    }

    public synchronized List<Issue> getIssues() {
        return List.copyOf(issues);
    }

    public synchronized List<Issue> getWorkQueue(Issue.Type type, Long projectId,
            Issue.Status status, String assignee) {
        return issues.stream()
                .filter(issue -> {
                    if (status != null) {
                        return issue.getStatus() == status;
                    }
                    return issue.getStatus() != Issue.Status.COMPLETED
                            && issue.getStatus() != Issue.Status.RESOLVED;
                })
                .filter(issue -> type == null || issue.getType() == type)
                .filter(issue -> projectId == null || issue.getProject().getId() == projectId)
                .filter(issue -> assignee == null || assignee.isBlank()
                        || assignee.equals(issue.getAssignee()))
                .sorted(Comparator.comparing(Issue::getUpdatedAt).reversed()
                        .thenComparingLong(Issue::getId))
                .toList();
    }

    public synchronized List<Issue> getOpenCveTasks() {
        return issues.stream()
                .filter(issue -> issue.getType() == Issue.Type.CVE_TASK)
                .filter(issue -> issue.getStatus() != Issue.Status.COMPLETED)
                .sorted(Comparator.comparing(
                        Issue::getDeadline,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparingLong(Issue::getId))
                .toList();
    }

    public synchronized Issue findById(long id) {
        for (Issue issue : issues) {
            if (issue.getId() == id) {
                return issue;
            }
        }
        throw new IllegalArgumentException("The selected request could not be found.");
    }

    public List<Issue.Status> getAllowedNextStatuses(Issue issue) {
        if (issue.getType() == Issue.Type.CVE_TASK) {
            return switch (issue.getStatus()) {
                case REGISTERED -> List.of(Issue.Status.ASSESSED);
                case ASSESSED -> List.of(Issue.Status.IN_PROGRESS);
                case IN_PROGRESS -> List.of(Issue.Status.COMPLETED);
                case COMPLETED -> List.of(Issue.Status.ASSESSED);
                default -> List.of();
            };
        }

        return switch (issue.getStatus()) {
            case OPEN -> List.of(Issue.Status.IN_DEVELOPMENT);
            case IN_DEVELOPMENT -> List.of(Issue.Status.IN_TESTING);
            case IN_TESTING -> List.of(Issue.Status.IN_DEVELOPMENT, Issue.Status.COMPLETED);
            case COMPLETED -> List.of(Issue.Status.OPEN);
            case REGISTERED -> List.of(Issue.Status.INVESTIGATING);
            case INVESTIGATING -> List.of(Issue.Status.RESOLVED);
            case RESOLVED -> List.of(Issue.Status.INVESTIGATING);
            default -> List.of();
        };
    }

    public void changeStatus(long id, Issue.Status newStatus,
            String note, LocalDateTime restoredAt) {
        changeStatus(id, newStatus, note, restoredAt, null, null);
    }

    public synchronized void changeStatus(long id, Issue.Status newStatus,
            String note, LocalDateTime restoredAt,
            String assignee, LocalDate deadline) {
        Issue issue = findById(id);

        if (newStatus == null || !getAllowedNextStatuses(issue).contains(newStatus)) {
            throw new IllegalArgumentException("Choose an allowed next status.");
        }

        String cleanNote = note == null ? "" : note.strip();
        LocalDateTime confirmedRestoration = null;

        if (newStatus == Issue.Status.ASSESSED
                && issue.getStatus() == Issue.Status.REGISTERED) {

            String selectedAssignee = validatePriorityAndAssignee(
                    issue.getPriority(), assignee);

            if (selectedAssignee == null) {
                throw new IllegalArgumentException(
                        "Assign a team member before assessment.");
            }

            if (deadline == null) {
                throw new IllegalArgumentException(
                        "Enter a deadline before assessment.");
            }

            issue.setAssessmentDetails(selectedAssignee, deadline);
        }

        if (newStatus == Issue.Status.RESOLVED) {
            if (restoredAt == null) {
                throw new IllegalArgumentException("Enter the time service was restored.");
            }
            if (restoredAt.isBefore(issue.getIncidentStart())) {
                throw new IllegalArgumentException(
                        "Restoration time must be at or after the incident start.");
            }
            cleanNote = requireText(cleanNote, "Enter a short resolution note.");
            confirmedRestoration = restoredAt;
        }

        if (issue.getStatus() == Issue.Status.RESOLVED) {
            cleanNote = requireText(cleanNote, "Enter a reason to reopen the incident.");
        }

        if (newStatus == Issue.Status.COMPLETED) {
            if (issue.getType() == Issue.Type.CVE_TASK) {
                cleanNote = requireText(cleanNote,
                        "Describe the solution and testing results.");
            } else {
                cleanNote = requireText(cleanNote,
                        "Enter a testing note to complete the request.");
            }
        }

        if (issue.getStatus() == Issue.Status.COMPLETED) {
            cleanNote = requireText(cleanNote,
                    "Enter a reason to reopen the issue.");
        }

        issue.recordStatusChange(newStatus, cleanNote.isEmpty() ? null : cleanNote,
                confirmedRestoration);
    }
}