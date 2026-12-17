package com.example.clienttracker;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.form.EditIssueForm;
import com.example.clienttracker.model.Issue;
import com.example.clienttracker.service.ClientService;
import com.example.clienttracker.service.IssueService;
import com.example.clienttracker.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.example.clienttracker.model.Issue.Priority.HIGH;
import static com.example.clienttracker.model.Issue.Status.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalStorageTests {
    @TempDir Path directory;

    private ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(ClientIssueTrackerApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.profiles.active=local", "--tracker.data-dir=" + directory);
    }

    @Test
    void reopeningTheSameDatabaseKeepsAllIssueTypesAndOrderedHistory() {
        long projectId, requestId, incidentId, cveId;
        LocalDate due = LocalDate.of(2027, 1, 15);
        LocalDateTime incidentStart = LocalDateTime.of(2026, 12, 16, 10, 0);

        try (var app = start()) {
            var clients = app.getBean(ClientService.class);
            var projects = app.getBean(ProjectService.class);
            var issues = app.getBean(IssueService.class);
            assertThat(clients.getClients()).isEmpty();
            long clientId = clients.addClient("Rīga").getId();
            projectId = projects.addProject(clientId, "Portal").getId();

            requestId = issues.addChangeRequest(projectId, "Hours", "Update hours", HIGH, null, due).getId();
            issues.changeStatus(requestId, IN_DEVELOPMENT, "Started", null);
            incidentId = issues.addIncident(projectId, "Sign-in", "Timeout", HIGH, "Anna",
                    incidentStart, "Users cannot sign in").getId();
            issues.changeStatus(incidentId, INVESTIGATING, null, null);
            issues.changeStatus(incidentId, RESOLVED, "Recovered", incidentStart.plusMinutes(20));
            cveId = issues.addCveTask(projectId, "Upgrade", "Update library", HIGH, null,
                    "cve-2026-1234", "Viewer", "1.0", null).getId();
            issues.changeStatus(cveId, ASSESSED, "Reviewed", null, "Mark", due);
            projects.deactivateProject(projectId);
            issues.editIssue(incidentId, new EditIssueForm("Sign-in", "Timeout", HIGH, "Anna", null,
                    incidentStart.minusMinutes(2), "Mobile users affected", null, null));
            issues.editIssue(cveId, new EditIssueForm("Upgrade", "Update library", HIGH, "Mark", due,
                    null, null, "1.1", "https://example.org/advisory"));
        }

        assertThat(directory.resolve("issuetracker.mv.db")).isRegularFile();
        try (var app = start()) {
            var projects = app.getBean(ProjectService.class);
            var issues = app.getBean(IssueService.class);
            assertThat(app.getBean(ClientService.class).getClients()).hasSize(1);
            assertThat(projects.getActiveProjects()).isEmpty();
            assertThat(issues.getIssues()).hasSize(3);
            Issue request = issues.findById(requestId);
            assertThat(request.getProject().getClient().getName()).isEqualTo("Rīga");
            assertThat(request.getStatus()).isEqualTo(IN_DEVELOPMENT);
            assertThat(request.getDeadline()).isEqualTo(due);

            Issue incident = issues.findById(incidentId);
            assertThat(incident.getIncidentStart()).isEqualTo(incidentStart.minusMinutes(2));
            assertThat(incident.getImpactSummary()).isEqualTo("Mobile users affected");
            assertThat(incident.getRestoredAt()).isEqualTo(incidentStart.plusMinutes(20));
            assertThat(incident.getStatusHistory()).extracting(Issue.StatusChange::newStatus)
                    .containsExactly(REGISTERED, INVESTIGATING, RESOLVED);
            assertThat(incident.getStatusHistory().getLast().note()).isEqualTo("Recovered");

            Issue cve = issues.findById(cveId);
            assertThat(cve.getCveDetails()).isEqualTo(new Issue.CveDetails(
                    "CVE-2026-1234", "Viewer", "1.1", "https://example.org/advisory"));
            assertThat(cve.getAssignee()).isEqualTo("Mark");
            assertThat(cve.getDeadline()).isEqualTo(due);
            assertThat(issues.getOpenCveTasks()).extracting(Issue::getId).containsExactly(cveId);

            projects.reactivateProject(projectId);
            assertThatThrownBy(() -> issues.addCveTask(projectId, "Duplicate", "Update", HIGH,
                    null, "CVE-2026-1234", "viewer", "2.0", null))
                    .isInstanceOf(InvalidFieldException.class).hasMessageContaining("already registered");
            issues.changeStatus(requestId, IN_TESTING, "Ready", null);
            assertThat(issues.findById(requestId).getStatusHistory()).extracting(Issue.StatusChange::newStatus)
                    .containsExactly(OPEN, IN_DEVELOPMENT, IN_TESTING);
        }
    }
}
