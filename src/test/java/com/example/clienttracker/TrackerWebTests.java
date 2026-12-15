package com.example.clienttracker;

import com.example.clienttracker.model.Issue;
import com.example.clienttracker.service.IssueService;
import com.example.clienttracker.service.ProjectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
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
        for (String path : new String[]{"/clients", "/projects", "/issues", "/issues/new", "/reports/cve"}) {
            mvc.perform(get("/")).andExpect(content().string(containsString("href=\"" + path + "\"")));
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().string(containsString("href=\"/\"")));
        }
        mvc.perform(get("/issues/1")).andExpect(content().string(containsString("In development")))
                .andExpect(content().string(not(containsString(">IN_DEVELOPMENT<"))));
        mvc.perform(get("/webjars/bootstrap/5.3.8/css/bootstrap.min.css")).andExpect(status().isOk());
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
    void forgedEditCannotChangeIssueIdentityOrHistory() throws Exception {
        Issue original = issues.findById(3);
        var history = original.getStatusHistory();
        var cve = original.getCveDetails();
        mvc.perform(post("/issues/3/edit").param("title", "New title").param("description", "Details")
                .param("priority", "LOW").param("assignee", "Anna").param("deadline", "2027-01-03")
                .param("projectId", "2").param("type", "INCIDENT").param("cveId", "CVE-2026-1234")
                .param("component", "Other").param("status", "COMPLETED"))
                .andExpect(redirectedUrl("/issues/3"));
        Issue saved = issues.findById(3);
        assertThat(saved.getProject().getId()).isEqualTo(1);
        assertThat(saved.getType()).isEqualTo(Issue.Type.CVE_TASK);
        assertThat(saved.getCveDetails()).isEqualTo(cve);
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
