package com.example.clienttracker;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.exception.ObjectNotFoundException;
import com.example.clienttracker.form.EditIssueForm;
import com.example.clienttracker.model.Client;
import com.example.clienttracker.model.Issue;
import com.example.clienttracker.model.Project;
import com.example.clienttracker.repository.IssueRepository;
import com.example.clienttracker.service.CveReportService;
import com.example.clienttracker.service.IssueService;
import com.example.clienttracker.service.ProjectService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.example.clienttracker.model.Issue.Priority.HIGH;
import static com.example.clienttracker.model.Issue.Priority.LOW;
import static com.example.clienttracker.model.Issue.Status.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IssueServiceTests {
    private final IssueRepository repository = mock(IssueRepository.class);
    private final IssueService issues = new IssueService(mock(ProjectService.class), repository);
    private final Project project = new Project(new Client("Client"), "Portal");

    @Test
    void editingAnUnassignedIncidentKeepsItsHistoryAndIdentity() {
        Issue issue = Issue.createIncident(project, "Login", "Details", LOW, null,
                LocalDateTime.now(), "Cannot sign in");
        when(repository.findForUpdate(1L)).thenReturn(Optional.of(issue));
        var history = issue.getStatusHistory();
        var due = LocalDate.now().plusDays(3);
        var start = issue.getIncidentStart().minusMinutes(5);
        issues.editIssue(1, new EditIssueForm(" Login timeout ", " Updated ", HIGH, "Anna", due,
                start, " Login unavailable ", null, null));

        assertThat(issue.getProject()).isSameAs(project);
        assertThat(issue.getStatusHistory()).isEqualTo(history);
        assertThat(issue.getStatus()).isEqualTo(REGISTERED);
        assertThat(EditIssueForm.from(issue)).isEqualTo(
                new EditIssueForm("Login timeout", "Updated", HIGH, "Anna", due,
                        start, "Login unavailable", null, null));
        assertThat(issue.getUpdatedAt()).isAfterOrEqualTo(issue.getCreatedAt());
    }

    @Test
    void assessmentRequirementsStillApplyWhenEditing() {
        Issue issue = cve();
        when(repository.findForUpdate(2L)).thenReturn(Optional.of(issue));
        var deadline = LocalDate.now();
        issues.changeStatus(2, ASSESSED, null, null, "Mark", deadline);
        var original = EditIssueForm.from(issue);
        for (var invalid : List.of(new EditIssueForm("Title", "Text", HIGH, null, deadline, null, null, "1.2", null),
                new EditIssueForm("Title", "Text", HIGH, "Anna", null, null, null, "1.2", null),
                new EditIssueForm("Title", "Text", HIGH, "Unknown", deadline, null, null, "1.2", null))) {
            assertThatThrownBy(() -> issues.editIssue(2, invalid)).isInstanceOf(InvalidFieldException.class);
            assertThat(EditIssueForm.from(issue)).isEqualTo(original);
        }
    }

    @Test
    void cannotSkipDevelopmentOrCompleteWithoutTestingNotes() {
        Issue issue = new Issue(project, "Request", "Description", LOW, null, null);
        when(repository.findForUpdate(1L)).thenReturn(Optional.of(issue));
        assertThatThrownBy(() -> issues.changeStatus(1, COMPLETED, "Done", null))
                .isInstanceOf(InvalidFieldException.class);
        issues.changeStatus(1, IN_DEVELOPMENT, null, null);
        issues.changeStatus(1, IN_TESTING, null, null);
        assertThatThrownBy(() -> issues.changeStatus(1, COMPLETED, " ", null))
                .isInstanceOf(InvalidFieldException.class).hasMessageContaining("testing note");
        assertThat(issue.getStatusHistory()).hasSize(3);
    }

    @Test
    void missingRecordsAreDifferentFromInvalidInput() {
        assertThatThrownBy(() -> issues.findById(99)).isInstanceOf(ObjectNotFoundException.class);
        assertThatThrownBy(() -> issues.changeStatus(99, OPEN, null, null))
                .isInstanceOf(ObjectNotFoundException.class);
    }

    @Test
    void exportQuotesCommasAndDoubleQuotesAndKeepsUnicode() {
        when(repository.findOpenCveTasks()).thenReturn(List.of(cve()));
        String csv = new String(new CveReportService(issues).exportCsv(), StandardCharsets.UTF_8);
        assertThat(csv).isEqualTo("Project,CVE ID,Component,Affected version,Assignee,Priority,Deadline,Status\r\n"
                + "\"Portal\",\"CVE-2025-1234\",\"Rīga, \"\"CSV\"\"\",\"1.2\",\"Unassigned\",\"Low\","
                + "\"No deadline\",\"Registered\"\r\n");
    }

    private Issue cve() {
        return Issue.createCveTask(project, "Upgrade", "Update the library", LOW, null,
                new Issue.CveDetails("CVE-2025-1234", "Rīga, \"CSV\"", "1.2", null));
    }
}
