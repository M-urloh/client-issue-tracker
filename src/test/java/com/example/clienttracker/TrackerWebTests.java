package com.example.clienttracker;

import com.example.clienttracker.model.Issue;
import com.example.clienttracker.service.IssueService;
import com.example.clienttracker.service.ProjectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TrackerWebTests {
    @Autowired IssueService issues;
    @Autowired ProjectService projects;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void navigationReachesAllSectionsAndDetailsHaveReadableLabels() throws Exception {
        mvc.perform(get("/")).andExpect(content().string(containsString("Demo database")));
        for (String path : new String[]{"/clients", "/projects", "/issues", "/issues/new", "/reports/cve"}) {
            mvc.perform(get("/")).andExpect(content().string(containsString("href=\"" + path + "\"")));
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().string(containsString("href=\"/\"")));
        }
        mvc.perform(get("/issues/1")).andExpect(content().string(containsString("In development")))
                .andExpect(content().string(not(containsString(">IN_DEVELOPMENT<"))));
        mvc.perform(get("/webjars/bootstrap/5.3.8/css/bootstrap.min.css")).andExpect(status().isOk());
    }

    @Test
    void changeRequestReturnsFromTestingAndCanReopenOnlyWithAReason() throws Exception {
        transition(1, "IN_DEVELOPMENT", "Started");
        transition(1, "IN_TESTING", "First test");
        transition(1, "IN_DEVELOPMENT", "Needs a correction");
        transition(1, "IN_TESTING", "Second test");
        transition(1, "COMPLETED", "Passed");
        String title = issues.findById(1).getTitle();
        mvc.perform(get("/issues")).andExpect(content().string(not(containsString(title))));
        mvc.perform(get("/issues").param("status", "COMPLETED").param("type", "CHANGE_REQUEST")
                .param("projectId", "2").param("assignee", "Anna")).andExpect(content().string(containsString(title)));

        mvc.perform(post("/issues/1/status").param("newStatus", "OPEN").param("note", " "))
                .andExpect(model().attributeHasFieldErrors("statusForm", "note"));
        assertThat(issues.findById(1).getStatusHistory()).hasSize(6);
        transition(1, "OPEN", "Regression");
        mvc.perform(get("/issues")).andExpect(content().string(containsString(title)));
        mvc.perform(get("/issues/1")).andExpect(content().string(containsString("Needs a correction")))
                .andExpect(content().string(containsString("Regression")));
    }

    @Test
    void incidentRejectsEarlyRestorationAndKeepsPreviousResolutionOnReopen() throws Exception {
        LocalDateTime start = issues.findById(2).getIncidentStart();
        LocalDateTime restored = start.plusMinutes(10).truncatedTo(ChronoUnit.MINUTES);
        mvc.perform(post("/issues/2/status").param("newStatus", "RESOLVED")
                .param("restoredAt", start.minusMinutes(1).toString()).param("note", "Too early"))
                .andExpect(model().attributeHasFieldErrors("statusForm", "restoredAt"));
        mvc.perform(post("/issues/2/status").param("newStatus", "RESOLVED")
                .param("restoredAt", restored.toString()).param("note", "Service restored"))
                .andExpect(redirectedUrl("/issues/2"));
        transition(2, "INVESTIGATING", "Outage returned");
        Issue incident = issues.findById(2);
        assertThat(incident.getRestoredAt()).isNull();
        assertThat(incident.getStatusHistory()).extracting(Issue.StatusChange::restoredAt)
                .containsExactly(null, null, restored, null);
        mvc.perform(get("/issues/2")).andExpect(content().string(containsString("Awaiting restoration")))
                .andExpect(content().string(containsString("Outage returned")));
    }

    @Test
    void cveReportAndDownloadFollowAssessmentCompletionAndReopening() throws Exception {
        String yesterday = LocalDate.now().minusDays(1).toString();
        mvc.perform(post("/issues/4/status").param("newStatus", "ASSESSED").param("assignee", "Anna"))
                .andExpect(model().attributeHasFieldErrors("statusForm", "deadline"));
        mvc.perform(post("/issues/4/status").param("newStatus", "ASSESSED")
                .param("assignee", "Anna").param("deadline", yesterday)).andExpect(redirectedUrl("/issues/4"));
        transition(4, "IN_PROGRESS", "Updating");
        transition(4, "COMPLETED", "Updated and verified");
        for (String path : new String[]{"/reports/cve", "/reports/cve/export"}) {
            mvc.perform(get(path)).andExpect(content().string(not(containsString("Image viewer"))));
        }

        transition(4, "ASSESSED", "Affected version still in use");
        mvc.perform(get("/reports/cve")).andExpect(content().string(containsString("Image viewer")));
        mvc.perform(get("/reports/cve/export")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"cve-report.csv\""))
                .andExpect(content().string(containsString("\"Image viewer\",\"2.1.0\",\"Anna\",\"Medium\",\""
                        + yesterday + " (Overdue)\",\"Assessed\"")));
    }

    private void transition(long id, String status, String note) throws Exception {
        mvc.perform(post("/issues/{id}/status", id).param("newStatus", status).param("note", note))
                .andExpect(redirectedUrl("/issues/" + id));
    }

    @Test
    void filteredQueueSurvivesDetailsAndEditingWithoutChangingTheNewAssignee() throws Exception {
        String filters = "?type=CHANGE_REQUEST&projectId=2&status=OPEN&assignee=Anna";
        String origin = "?queueType=CHANGE_REQUEST&queueProject=2&queueStatus=OPEN&queueAssignee=Anna";
        String query = origin.replace("&", "&amp;");
        mvc.perform(get("/issues" + filters))
                .andExpect(content().string(containsString("href=\"/issues/1" + query + "\"")));
        mvc.perform(get("/issues/1" + origin))
                .andExpect(content().string(containsString("href=\"/issues" + filters.replace("&", "&amp;") + "\"")))
                .andExpect(content().string(containsString("href=\"/issues/1/edit" + query + "\"")));
        mvc.perform(get("/issues/1/edit" + origin))
                .andExpect(content().string(containsString("href=\"/issues/1" + query + "\"")))
                .andExpect(content().string(containsString("action=\"/issues/1/edit" + query + "\"")));
        mvc.perform(post("/issues/1/edit" + origin).param("title", " ").param("description", "Details")
                .param("priority", "HIGH").param("assignee", "Mark"))
                .andExpect(model().attributeHasFieldErrors("editIssueForm", "title"))
                .andExpect(content().string(containsString("action=\"/issues/1/edit" + query + "\"")));
        mvc.perform(post("/issues/1/edit" + origin).param("title", "Hours").param("description", "Details")
                .param("priority", "HIGH").param("assignee", "Mark"))
                .andExpect(redirectedUrl("/issues/1" + origin));
        assertThat(issues.findById(1).getAssignee()).isEqualTo("Mark");
        mvc.perform(get("/issues" + filters)).andExpect(content().string(containsString("No issues match")));
    }

    @Test
    void statusChangesPreserveQueueFiltersEvenWhenTheIssueLeavesTheList() throws Exception {
        mvc.perform(get("/issues/1?queueStatus=OPEN"))
                .andExpect(content().string(containsString("action=\"/issues/1/status?queueStatus=OPEN\"")));
        mvc.perform(post("/issues/1/status?queueStatus=OPEN").param("newStatus", "COMPLETED"))
                .andExpect(model().attributeHasFieldErrors("statusForm", "newStatus"))
                .andExpect(content().string(containsString("href=\"/issues?status=OPEN\"")));
        mvc.perform(post("/issues/1/status?queueStatus=OPEN").param("newStatus", "IN_DEVELOPMENT"))
                .andExpect(redirectedUrl("/issues/1?queueStatus=OPEN"));
        mvc.perform(get("/issues?status=OPEN")).andExpect(content().string(containsString("No issues match")));
        mvc.perform(get("/issues")).andExpect(content().string(containsString("Update opening hours")));
    }

    @Test
    void cveReportLinksReturnToTheReportAfterEditingAndAssessment() throws Exception {
        mvc.perform(get("/reports/cve")).andExpect(content().string(containsString("href=\"/issues/4?fromReport=true\"")));
        mvc.perform(get("/issues/4?fromReport=true"))
                .andExpect(content().string(containsString("Back to CVE report")))
                .andExpect(content().string(containsString("href=\"/issues/4/edit?fromReport=true\"")));
        mvc.perform(post("/issues/4/edit?fromReport=true").param("title", "Viewer").param("description", "Details")
                .param("priority", "HIGH").param("affectedVersion", "2.3.4"))
                .andExpect(redirectedUrl("/issues/4?fromReport=true"));
        mvc.perform(post("/issues/4/status?fromReport=true").param("newStatus", "ASSESSED")
                .param("assignee", "Mark").param("deadline", "2027-01-15"))
                .andExpect(redirectedUrl("/issues/4?fromReport=true"));
        mvc.perform(get("/reports/cve")).andExpect(content().string(containsString("2.3.4")))
                .andExpect(content().string(containsString("2027-01-15")));
    }

    @Test
    void unfilteredAndDirectLinksStaySimple() throws Exception {
        mvc.perform(get("/issues?type=&projectId=&status=&assignee="))
                .andExpect(content().string(containsString("href=\"/issues/1\"")));
        mvc.perform(get("/issues/1"))
                .andExpect(content().string(containsString("href=\"/issues/1/edit\"")))
                .andExpect(content().string(containsString("href=\"/issues\">← Back to work queue")));
    }

    @Test
    void invalidQueueFiltersReturnAnEditableFormAndKeepValidSelections() throws Exception {
        for (String field : new String[]{"type", "projectId", "status", "assignee"}) {
            mvc.perform(get("/issues").param(field, "unknown"))
                    .andExpect(status().isBadRequest()).andExpect(view().name("work-queue"))
                    .andExpect(model().attributeHasFieldErrors("queueFilters", field))
                    .andExpect(content().string(containsString("Reset")))
                    .andExpect(content().string(not(containsString("No issues match"))));
        }
        mvc.perform(get("/issues").param("projectId", "999").param("assignee", "Anna"))
                .andExpect(status().isBadRequest())
                .andExpect(model().attributeHasFieldErrors("queueFilters", "projectId"))
                .andExpect(content().string(containsString("value=\"Anna\" selected")));
        mvc.perform(get("/issues").param("projectId", "3").param("type", "").param("assignee", ""))
                .andExpect(status().isOk()).andExpect(content().string(containsString("No issues match")));
    }

    @Test
    void invalidParentReferencesKeepDraftsWithoutSavingRecords() throws Exception {
        int projectCount = projects.getProjects().size();
        int issueCount = issues.getIssues().size();
        mvc.perform(post("/projects").param("clientId", "999").param("name", "Project draft"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("projectForm", "clientId"))
                .andExpect(content().string(containsString("Project draft")));
        mvc.perform(post("/issues").param("projectId", "999").param("title", "Issue draft")
                .param("description", "Details").param("priority", "HIGH").param("type", "CHANGE_REQUEST"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("newIssueForm", "projectId"))
                .andExpect(content().string(containsString("Issue draft")));
        assertThat(projects.getProjects()).hasSize(projectCount);
        assertThat(issues.getIssues()).hasSize(issueCount);
    }

    @Test
    void deactivatingTheLastProjectDoesNotHideAnAlreadySubmittedDraft() throws Exception {
        projects.deactivateProject(1);
        projects.deactivateProject(2);
        mvc.perform(get("/issues/new")).andExpect(content().string(not(containsString("name=\"title\""))));
        mvc.perform(post("/issues").param("projectId", "1").param("title", "Keep this title")
                .param("description", "Draft details").param("priority", "HIGH").param("type", "CHANGE_REQUEST"))
                .andExpect(model().attributeHasFieldErrors("newIssueForm", "projectId"))
                .andExpect(content().string(containsString("Keep this title")))
                .andExpect(content().string(containsString("Draft details")))
                .andExpect(content().string(containsString("Choose an active project.")));
    }

    @Test
    void nonexistentRecordsReturn404() throws Exception {
        for (String path : new String[]{"/clients/999/edit", "/projects/999/edit", "/issues/999", "/issues/999/edit"}) {
            mvc.perform(get(path)).andExpect(status().isNotFound());
        }
    }

    @Test
    void projectRenameChecksTheOwnerAndReactivationRestoresRegistration() throws Exception {
        mvc.perform(post("/projects/3/edit").param("name", " client PORTAL "))
                .andExpect(model().attributeHasFieldErrors("nameForm", "name"));
        mvc.perform(post("/projects/3/edit").param("name", " Public website "))
                .andExpect(redirectedUrl("/projects"));
        assertThat(projects.findById(3).getName()).isEqualTo("Public website");
        assertThat(projects.findById(3).isActive()).isFalse();
        mvc.perform(post("/projects/3/reactivate")).andExpect(redirectedUrl("/projects"));
        assertThat(projects.getActiveProjects()).extracting("id").contains(3L);
        mvc.perform(post("/projects/3/deactivate")).andExpect(redirectedUrl("/projects"));
        assertThat(projects.getActiveProjects()).extracting("id").doesNotContain(3L);
    }

    @Test
    void editPageShowsOnlyTheRelevantIncidentAndCveInputs() throws Exception {
        mvc.perform(get("/issues/1/edit")).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"incidentStart\""))))
                .andExpect(content().string(not(containsString("name=\"affectedVersion\""))));
        mvc.perform(get("/issues/2/edit")).andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"incidentStart\"")))
                .andExpect(content().string(containsString("Clients cannot open their requests.")))
                .andExpect(content().string(not(containsString("name=\"advisoryLink\""))));
        mvc.perform(get("/issues/3/edit")).andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"1.2.0\"")))
                .andExpect(content().string(containsString("name=\"advisoryLink\"")))
                .andExpect(content().string(not(containsString("name=\"cveId\""))))
                .andExpect(content().string(not(containsString("name=\"component\""))))
                .andExpect(content().string(not(containsString("name=\"impactSummary\""))));
    }

    @Test
    void incidentEditsRespectPastRestorationsEvenAfterReopening() throws Exception {
        var start = issues.findById(2).getIncidentStart();
        assertThat(start).isEqualTo(start.truncatedTo(ChronoUnit.MINUTES));
        issues.changeStatus(2, Issue.Status.RESOLVED, "Recovered", start);
        transition(2, "INVESTIGATING", "Outage returned");
        Issue incident = issues.findById(2);
        var history = incident.getStatusHistory();
        var updated = incident.getUpdatedAt();

        mvc.perform(post("/issues/2/edit").param("title", "Sign-in").param("description", "Details")
                .param("priority", "HIGH").param("incidentStart", start.plusSeconds(1).toString())
                .param("impactSummary", "Draft impact"))
                .andExpect(model().attributeHasFieldErrors("editIssueForm", "incidentStart"))
                .andExpect(content().string(containsString("Draft impact")));
        assertThat(incident.getUpdatedAt()).isEqualTo(updated);
        assertThat(incident.getTitle()).isEqualTo("Sign-in interrupted");
        assertThat(incident.getIncidentStart()).isEqualTo(start);

        mvc.perform(post("/issues/2/edit").param("title", "Sign-in").param("description", "Details")
                .param("priority", "HIGH").param("incidentStart", start.minusSeconds(1).toString())
                .param("impactSummary", " Only mobile users affected "))
                .andExpect(redirectedUrl("/issues/2"));
        assertThat(incident.getIncidentStart()).isEqualTo(start.minusSeconds(1));
        assertThat(incident.getImpactSummary()).isEqualTo("Only mobile users affected");
        assertThat(incident.getStatusHistory()).isEqualTo(history);
        assertThat(incident.getRestoredAt()).isNull();
    }

    @Test
    void blankIncidentFieldsAreRejectedOnEdit() throws Exception {
        mvc.perform(post("/issues/2/edit").param("title", "Login").param("description", "Details")
                .param("priority", "HIGH").param("incidentStart", "").param("impactSummary", "Offline"))
                .andExpect(model().attributeHasFieldErrors("editIssueForm", "incidentStart"));
        mvc.perform(post("/issues/2/edit").param("title", "Login").param("description", "Details")
                .param("priority", "HIGH").param("incidentStart", "2026-12-15T10:15").param("impactSummary", " "))
                .andExpect(model().attributeHasFieldErrors("editIssueForm", "impactSummary"));
        assertThat(issues.findById(2).getTitle()).isEqualTo("Sign-in interrupted");
    }

    @Test
    void invalidCveChangesKeepDraftAndDoNotAlterSavedValues() throws Exception {
        Issue task = issues.findById(4);
        var original = task.getCveDetails();
        mvc.perform(post("/issues/4/edit").param("title", "Update").param("description", "Details")
                .param("priority", "LOW").param("affectedVersion", "  "))
                .andExpect(model().attributeHasFieldErrors("editIssueForm", "affectedVersion"));
        mvc.perform(post("/issues/4/edit").param("title", "Update").param("description", "Details")
                .param("priority", "LOW").param("affectedVersion", "2.3.4")
                .param("advisoryLink", "ftp://example.org/advisory"))
                .andExpect(model().attributeHasFieldErrors("editIssueForm", "advisoryLink"))
                .andExpect(content().string(containsString("value=\"2.3.4\"")));
        assertThat(task.getCveDetails()).isEqualTo(original);
        assertThat(task.getTitle()).isEqualTo("Review image component");
    }

    @Test
    void editedVersionAppearsInBothReportsAndAdvisoryCanBeCleared() throws Exception {
        projects.deactivateProject(2);
        var history = issues.findById(4).getStatusHistory();
        mvc.perform(post("/issues/4/edit").param("title", "Update").param("description", "Details")
                .param("priority", "LOW").param("affectedVersion", " 2.3.4 ")
                .param("advisoryLink", " https://example.org/advisory "))
                .andExpect(redirectedUrl("/issues/4"));
        mvc.perform(get("/issues/4")).andExpect(content().string(containsString("href=\"https://example.org/advisory\"")));
        mvc.perform(get("/reports/cve")).andExpect(content().string(containsString(">2.3.4<")));
        mvc.perform(get("/reports/cve/export"))
                .andExpect(content().string(containsString("\"Image viewer\",\"2.3.4\"")));
        mvc.perform(post("/issues/4/edit").param("title", "Update").param("description", "Details")
                .param("priority", "LOW").param("affectedVersion", "2.3.4").param("advisoryLink", ""))
                .andExpect(redirectedUrl("/issues/4"));
        assertThat(issues.findById(4).getCveDetails().advisoryLink()).isNull();
        assertThat(issues.findById(4).getStatusHistory()).isEqualTo(history);
    }

    @Test
    void forgedEditCannotChangeIssueIdentityOrHistory() throws Exception {
        Issue original = issues.findById(3);
        var history = original.getStatusHistory();
        var cve = original.getCveDetails();
        mvc.perform(post("/issues/3/edit").param("title", "New title").param("description", "Details")
                .param("priority", "LOW").param("assignee", "Anna").param("deadline", "2027-01-03")
                .param("projectId", "2").param("type", "INCIDENT").param("cveId", "CVE-2026-1234")
                .param("component", "Other").param("status", "COMPLETED")
                .param("affectedVersion", cve.affectedVersion()).param("impactSummary", "Ignore this"))
                .andExpect(redirectedUrl("/issues/3"));
        Issue saved = issues.findById(3);
        assertThat(saved.getProject().getId()).isEqualTo(1);
        assertThat(saved.getType()).isEqualTo(Issue.Type.CVE_TASK);
        assertThat(saved.getCveDetails()).isEqualTo(cve);
        assertThat(saved.getImpactSummary()).isNull();
        assertThat(saved.getStatusHistory()).isEqualTo(history);
        assertThat(saved.getStatus()).isEqualTo(Issue.Status.ASSESSED);
        assertThat(saved.getDeadline()).isEqualTo(LocalDate.of(2027, 1, 3));
        assertThat(saved.getAssignee()).isEqualTo("Anna");
        mvc.perform(get("/issues/3/edit")).andExpect(content().string(containsString("2027-01-03")));
    }

    @Test
    void registrationRejectsInactiveProjectsAndInvalidAdvisories() throws Exception {
        mvc.perform(post("/issues").param("projectId", "3").param("title", "Test")
                .param("description", "Details").param("type", "CHANGE_REQUEST").param("priority", "HIGH"))
                .andExpect(model().attributeHasFieldErrors("newIssueForm", "projectId"));
        mvc.perform(post("/issues").param("projectId", "1").param("title", "Test")
                .param("description", "Details").param("type", "CVE_TASK").param("priority", "HIGH")
                .param("cveId", "CVE-2025-1234").param("component", "Portal").param("affectedVersion", "1")
                .param("advisoryLink", "file:///local"))
                .andExpect(model().attributeHasFieldErrors("newIssueForm", "advisoryLink"));
    }

    @Test
    void invalidFormsKeepEnteredTextAndDoNotWrite() throws Exception {
        int count = issues.getIssues().size();
        mvc.perform(post("/issues").param("title", "Keep this title").param("type", "INCIDENT")
                .param("description", "  ").param("priority", "HIGH"))
                .andExpect(model().attributeHasFieldErrors("newIssueForm", "description", "projectId"))
                .andExpect(content().string(containsString("Keep this title")));
        mvc.perform(post("/issues").param("title", "Example").param("type", "INCIDENT")
                .param("description", "Test").param("priority", "HIGH").param("projectId", "1"))
                .andExpect(model().attributeHasFieldErrors("newIssueForm", "incidentStart"));
        mvc.perform(post("/issues").param("priority", "UNKNOWN").param("deadline", "invalid"))
                .andExpect(model().attributeHasFieldErrors("newIssueForm", "priority", "deadline"));
        mvc.perform(post("/issues/1/status").param("newStatus", "NOT_A_STATUS"))
                .andExpect(model().attributeHasFieldErrors("statusForm", "newStatus"));
        mvc.perform(post("/clients").param("name", "  "))
                .andExpect(model().attributeHasFieldErrors("nameForm", "name"));
        mvc.perform(post("/projects").param("name", "Unowned"))
                .andExpect(model().attributeHasFieldErrors("projectForm", "clientId"));
        assertThat(issues.getIssues()).hasSize(count);
    }
}
