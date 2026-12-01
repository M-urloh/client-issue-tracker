package com.example.clienttracker.service;

import com.example.clienttracker.model.Issue;
import com.example.clienttracker.model.Project;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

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

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Enter a title.");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Enter a description.");
        }
        if (priority == null) {
            throw new IllegalArgumentException("Choose a priority.");
        }

        String selectedAssignee = null;
        if (assignee != null && !assignee.isBlank()) {
            selectedAssignee = assignee.strip();
            if (!teamMembers.contains(selectedAssignee)) {
                throw new IllegalArgumentException("Choose a team member from the list.");
            }
        }

        Issue issue = new Issue(nextId, project, title.strip(), description.strip(),
                priority, selectedAssignee, deadline);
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

    public synchronized Issue findById(long id) {
        for (Issue issue : issues) {
            if (issue.getId() == id) {
                return issue;
            }
        }
        throw new IllegalArgumentException("The selected request could not be found.");
    }

    public List<Issue.Status> getAllowedNextStatuses(Issue issue) {
        return switch (issue.getStatus()) {
            case OPEN -> List.of(Issue.Status.IN_DEVELOPMENT);
            case IN_DEVELOPMENT -> List.of(Issue.Status.IN_TESTING);
            case IN_TESTING -> List.of(Issue.Status.IN_DEVELOPMENT, Issue.Status.COMPLETED);
            case COMPLETED -> List.of(Issue.Status.OPEN);
        };
    }

    public synchronized void changeStatus(long id, Issue.Status newStatus, String note) {
        Issue issue = findById(id);

        if (newStatus == null || !getAllowedNextStatuses(issue).contains(newStatus)) {
            throw new IllegalArgumentException("Choose an allowed next status.");
        }

        String cleanNote = note == null ? "" : note.strip();

        if (newStatus == Issue.Status.COMPLETED && cleanNote.isEmpty()) {
            throw new IllegalArgumentException("Enter a testing note to complete the request.");
        }

        if (issue.getStatus() == Issue.Status.COMPLETED && cleanNote.isEmpty()) {
            throw new IllegalArgumentException("Enter a reason to reopen the request.");
        }

        issue.recordStatusChange(newStatus, cleanNote.isEmpty() ? null : cleanNote);
    }
}