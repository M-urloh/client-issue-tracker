package com.example.clienttracker;

import com.example.clienttracker.model.Issue;
import com.example.clienttracker.model.Issue.Priority;
import com.example.clienttracker.model.Issue.Status;
import com.example.clienttracker.model.Issue.Type;
import com.example.clienttracker.service.CveReportService;
import com.example.clienttracker.service.IssueService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class IssuePersistenceTests {
    @Autowired IssueService issues;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired TransactionTemplate transactions;

    @Test
    void seedDataSupportsQueueFiltersAndDeadlineOrdering() {
        assertThat(issues.getWorkQueue(null, null, null, "")).extracting(Issue::getType)
                .contains(Type.CHANGE_REQUEST, Type.INCIDENT, Type.CVE_TASK);
        assertThat(issues.getWorkQueue(Type.CVE_TASK, 1L, Status.ASSESSED, "Mark"))
                .extracting(issue -> issue.getCveDetails().component()).containsExactly("Reports, CSV");
        assertThat(issues.getOpenCveTasks()).extracting(Issue::getDeadline)
                .containsExactly(LocalDate.now().minusDays(1), null);
    }

    @Test
    @Transactional
    void sameCveCanAffectOtherComponentsOrProjectsAndTodaysTiesFollowIdOrder() {
        var due = LocalDate.now();
        var otherComponent = issues.addCveTask(1, "Upgrade", "Update library", Priority.HIGH, null,
                "CVE-2025-12345", "New library", "1.1", null);
        var otherProject = issues.addCveTask(2, "Upgrade", "Update library", Priority.HIGH, null,
                "CVE-2025-12345", "Reports, CSV", "1.2", null);
        issues.changeStatus(otherProject.getId(), Status.ASSESSED, null, null, "Anna", due);
        issues.changeStatus(otherComponent.getId(), Status.ASSESSED, null, null, "Mark", due);

        var rows = new CveReportService(issues).openTasks();
        assertThat(rows).extracting(CveReportService.Row::issueId)
                .containsExactly(3L, otherComponent.getId(), otherProject.getId(), 4L);
        assertThat(rows).extracting(CveReportService.Row::overdue)
                .containsExactly(true, false, false, false);
    }

    @Test
    @Transactional
    void reopeningKeepsTheOriginalRestorationInOrderedHistory() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 9, 0);
        long id = issues.addIncident(1, "Sign-in", "Login timed out", Priority.HIGH,
                "Anna", start, "Users cannot sign in").getId();
        issues.changeStatus(id, Status.INVESTIGATING, null, null);
        issues.changeStatus(id, Status.RESOLVED, "Recovered", start.plusMinutes(20));
        issues.changeStatus(id, Status.INVESTIGATING, "Failed again", null);
        entityManager.flush();
        entityManager.clear();

        Issue reopened = issues.findById(id);
        assertThat(reopened.getRestoredAt()).isNull();
        assertThat(reopened.getStatusHistory()).extracting(Issue.StatusChange::newStatus)
                .containsExactly(Status.REGISTERED, Status.INVESTIGATING, Status.RESOLVED, Status.INVESTIGATING);
        Issue.StatusChange resolution = reopened.getStatusHistory().get(2);
        assertThat(resolution.note()).isEqualTo("Recovered");
        assertThat(resolution.restoredAt()).isEqualTo(start.plusMinutes(20));
    }

    @Test
    void rollingBackAStatusChangeRollsBackItsHistoryEntry() {
        transactions.executeWithoutResult(transaction -> {
            issues.changeStatus(1, Status.IN_DEVELOPMENT, "Starting work", null);
            entityManager.flush();
            assertThat(jdbc.queryForObject("select count(*) from status_history where issue_id = 1",
                    Integer.class)).isEqualTo(2);
            transaction.setRollbackOnly();
        });

        Issue original = issues.findById(1);
        assertThat(original.getStatus()).isEqualTo(Status.OPEN);
        assertThat(original.getStatusHistory()).hasSize(1);
    }

    @Test
    @Transactional
    void databaseRejectsDuplicateCvesEvenWhenApplicationValidationIsBypassed() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into issues (project_id, type, title, description, priority, cve_id,
                                    component, affected_version, status, created_at, updated_at)
                values (1, 'CVE_TASK', 'Duplicate', 'Test', 'HIGH', 'CVE-2025-12345',
                        'reports, csv', '2.0', 'REGISTERED', current_timestamp, current_timestamp)
                """)).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("UK_ISSUE_PROJECT_CVE_COMPONENT");
    }
}
