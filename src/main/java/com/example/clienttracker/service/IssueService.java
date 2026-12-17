package com.example.clienttracker.service;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.exception.ObjectNotFoundException;
import com.example.clienttracker.form.EditIssueForm;
import com.example.clienttracker.form.NewIssueForm;
import com.example.clienttracker.form.QueueFilters;
import com.example.clienttracker.model.Issue;
import com.example.clienttracker.model.Project;
import com.example.clienttracker.repository.IssueRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class IssueService {
    private final ProjectService projectService;
    private final IssueRepository issueRepository;
    private final List<String> teamMembers = List.of("Anna", "Mark");

    public IssueService(ProjectService projectService, IssueRepository issueRepository) {
        this.issueRepository = issueRepository;
        this.projectService = projectService;
    }

    @Transactional
    public Issue createIssue(NewIssueForm form) {
        return switch (form.type()) {
            case CHANGE_REQUEST -> addChangeRequest(form.projectId(), form.title(), form.description(),
                    form.priority(), form.assignee(), form.deadline());
            case INCIDENT -> addIncident(form.projectId(), form.title(), form.description(),
                    form.priority(), form.assignee(), form.incidentStart(), form.impactSummary());
            case CVE_TASK -> addCveTask(form.projectId(), form.title(), form.description(),
                    form.priority(), form.assignee(), form.cveId(), form.component(),
                    form.affectedVersion(), form.advisoryLink());
        };
    }

    @Transactional
    public void editIssue(long id, EditIssueForm form) {
        Issue issue = lockIssue(id);
        String title = requireText("title", form.title(), "Enter a title.");
        String description = requireText("description", form.description(), "Enter a description.");
        String assignee = validatePriorityAndAssignee(form.priority(), form.assignee());
        if (issue.getType() == Issue.Type.INCIDENT) {
            String impact = validateIncident(form.incidentStart(), form.impactSummary());
            for (Issue.StatusChange change : issue.getStatusHistory()) {
                if (change.restoredAt() != null && change.restoredAt().isBefore(form.incidentStart())) {
                    throw new InvalidFieldException("incidentStart",
                            "The incident cannot start after a recorded restoration.");
                }
            }
            issue.editIncidentDetails(form.incidentStart(), impact);
        } else if (issue.getType() == Issue.Type.CVE_TASK) {
            if (issue.getStatus() != Issue.Status.REGISTERED) {
                if (assignee == null) {
                    throw new InvalidFieldException("assignee", "An assessed CVE needs an assignee.");
                }
                if (form.deadline() == null) {
                    throw new InvalidFieldException("deadline", "An assessed CVE needs a deadline.");
                }
            }
            String version = requireText("affectedVersion", form.affectedVersion(), "Enter the affected version.");
            issue.editCveDetails(version, validateAdvisoryLink(form.advisoryLink()));
        }
        issue.edit(title, description, form.priority(), assignee, form.deadline());
    }

    private Issue lockIssue(long id) {
        return issueRepository.findForUpdate(id)
                .orElseThrow(() -> new ObjectNotFoundException("Issue", id));
    }

    @Transactional
    public Issue addChangeRequest(long projectId, String title,
            String description, Issue.Priority priority, String assignee,
            LocalDate deadline) {
        Project project = projectService.requireActiveProject(projectId);
        String cleanTitle = requireText("title", title, "Enter a title.");
        String cleanDescription = requireText("description", description, "Enter a description.");
        String selectedAssignee = validatePriorityAndAssignee(priority, assignee);

        Issue issue = new Issue(project, cleanTitle, cleanDescription,
                priority, selectedAssignee, deadline);
        return issueRepository.save(issue);
    }

    @Transactional
    public Issue addIncident(long projectId, String title,
            String description, Issue.Priority priority, String assignee,
            LocalDateTime incidentStart, String impactSummary) {
        Project project = projectService.requireActiveProject(projectId);
        String cleanTitle = requireText("title", title, "Enter a title.");
        String cleanDescription = requireText("description", description, "Enter a description.");
        String selectedAssignee = validatePriorityAndAssignee(priority, assignee);

        String cleanImpact = validateIncident(incidentStart, impactSummary);

        Issue issue = Issue.createIncident(project, cleanTitle, cleanDescription,
                priority, selectedAssignee, incidentStart, cleanImpact);
        return issueRepository.save(issue);
    }

    @Transactional
    public Issue addCveTask(long projectId, String title,
            String description, Issue.Priority priority, String assignee,
            String cveId, String component, String affectedVersion, String advisoryLink) {
        Project project = projectService.requireActiveProject(projectId);
        String cleanTitle = requireText("title", title, "Enter a title.");
        String cleanDescription = requireText("description", description, "Enter a description.");
        String selectedAssignee = validatePriorityAndAssignee(priority, assignee);

        String cleanCveId = normalizeCveId(cveId);
        String cleanComponent = requireText("component", component, "Enter the component name.");
        String cleanVersion = requireText("affectedVersion", affectedVersion, "Enter the affected version.");
        String cleanLink = validateAdvisoryLink(advisoryLink);

        if (issueRepository.existsByProject_IdAndCveDetails_CveIdAndCveDetails_ComponentIgnoreCase(
                projectId, cleanCveId, cleanComponent)) {
            throw new InvalidFieldException("cveId",
                    "This CVE is already registered for this project and component.");
        }

        Issue.CveDetails details = new Issue.CveDetails(
                cleanCveId, cleanComponent, cleanVersion, cleanLink);
        Issue issue = Issue.createCveTask(project, cleanTitle,
                cleanDescription, priority, selectedAssignee, details);
        return issueRepository.save(issue);
    }

    private String validateIncident(LocalDateTime incidentStart, String impactSummary) {
        if (incidentStart == null) {
            throw new InvalidFieldException("incidentStart", "Enter the incident start time.");
        }
        return requireText("impactSummary", impactSummary, "Describe how users were affected.");
    }

    private String validateAdvisoryLink(String link) {
        if (link == null || link.isBlank()) {
            return null;
        }
        try {
            URI uri = new URI(link.strip());
            if (uri.getHost() != null && ("https".equalsIgnoreCase(uri.getScheme())
                    || "http".equalsIgnoreCase(uri.getScheme()))) {
                return uri.toString();
            }
        } catch (URISyntaxException ignored) {
            // Show the same field error for malformed URLs and unsupported schemes.
        }
        throw new InvalidFieldException("advisoryLink", "Enter an HTTP or HTTPS advisory URL.");
    }

    private String requireText(String field, String value, String errorMessage) {
        if (value == null || value.isBlank()) {
            throw new InvalidFieldException(field, errorMessage);
        }
        return value.strip();
    }

    private String normalizeCveId(String value) {
        String cveId = requireText("cveId", value, "Enter a CVE ID.")
                .toUpperCase(Locale.ROOT);

        if (!cveId.matches("CVE-[0-9]{4}-[0-9]{4,}")) {
            throw new InvalidFieldException("cveId",
                    "Use the format CVE-YYYY-NNNN, with at least four digits at the end.");
        }

        return cveId;
    }

    private String validatePriorityAndAssignee(Issue.Priority priority, String assignee) {
        if (priority == null) {
            throw new InvalidFieldException("priority", "Choose a priority.");
        }
        return validateAssignee(assignee);
    }

    private String validateAssignee(String assignee) {
        if (assignee == null || assignee.isBlank()) {
            return null;
        }

        String selectedAssignee = assignee.strip();
        if (!teamMembers.contains(selectedAssignee)) {
            throw new InvalidFieldException("assignee", "Choose a team member from the list.");
        }
        return selectedAssignee;
    }

    public List<String> getTeamMembers() {
        return teamMembers;
    }

    public List<Issue> getIssues() {
        return issueRepository.findAll(Sort.by("id"));
    }

    public List<Issue> getWorkQueue(QueueFilters filters, List<Project> projects) {
        if (filters.projectId() != null && projects.stream().noneMatch(p -> p.getId() == filters.projectId())) {
            throw new InvalidFieldException("projectId", "Choose a project from the list.");
        }
        return getWorkQueue(filters.type(), filters.projectId(), filters.status(), filters.assignee());
    }

    public List<Issue> getWorkQueue(Issue.Type type, Long projectId,
            Issue.Status status, String assignee) {
        return issueRepository.findWorkQueue(type, projectId, status, validateAssignee(assignee));
    }

    public List<Issue> getOpenCveTasks() {
        return issueRepository.findOpenCveTasks();
    }

    public Issue findById(long id) {
        return issueRepository.findById(id)
                .orElseThrow(() -> new ObjectNotFoundException("Issue", id));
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

    @Transactional
    public void changeStatus(long id, Issue.Status newStatus,
            String note, LocalDateTime restoredAt) {
        changeStatus(id, newStatus, note, restoredAt, null, null);
    }

    @Transactional
    public void changeStatus(long id, Issue.Status newStatus,
            String note, LocalDateTime restoredAt,
            String assignee, LocalDate deadline) {
        Issue issue = lockIssue(id);

        if (newStatus == null || !getAllowedNextStatuses(issue).contains(newStatus)) {
            throw new InvalidFieldException("newStatus", "Choose an allowed next status.");
        }

        String cleanNote = note == null ? "" : note.strip();
        LocalDateTime confirmedRestoration = null;

        if (newStatus == Issue.Status.ASSESSED
                && issue.getStatus() == Issue.Status.REGISTERED) {

            String selectedAssignee = validatePriorityAndAssignee(
                    issue.getPriority(), assignee);

            if (selectedAssignee == null) {
                throw new InvalidFieldException("assignee",
                        "Assign a team member before assessment.");
            }

            if (deadline == null) {
                throw new InvalidFieldException("deadline",
                        "Enter a deadline before assessment.");
            }

            issue.setAssessmentDetails(selectedAssignee, deadline);
        }

        if (newStatus == Issue.Status.RESOLVED) {
            if (restoredAt == null) {
                throw new InvalidFieldException("restoredAt", "Enter the time service was restored.");
            }
            if (restoredAt.isBefore(issue.getIncidentStart())) {
                throw new InvalidFieldException("restoredAt",
                        "Restoration time must be at or after the incident start.");
            }
            cleanNote = requireText("note", cleanNote, "Enter a short resolution note.");
            confirmedRestoration = restoredAt;
        }

        if (issue.getStatus() == Issue.Status.RESOLVED) {
            cleanNote = requireText("note", cleanNote, "Enter a reason to reopen the incident.");
        }

        if (newStatus == Issue.Status.COMPLETED) {
            if (issue.getType() == Issue.Type.CVE_TASK) {
                cleanNote = requireText("note", cleanNote,
                        "Describe the solution and testing results.");
            } else {
                cleanNote = requireText("note", cleanNote,
                        "Enter a testing note to complete the request.");
            }
        }

        if (issue.getStatus() == Issue.Status.COMPLETED) {
            cleanNote = requireText("note", cleanNote,
                    "Enter a reason to reopen the issue.");
        }

        issue.recordStatusChange(newStatus, cleanNote.isEmpty() ? null : cleanNote,
                confirmedRestoration);
    }
}
