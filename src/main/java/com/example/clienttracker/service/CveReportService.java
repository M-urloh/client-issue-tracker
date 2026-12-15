package com.example.clienttracker.service;

import com.example.clienttracker.model.Issue;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class CveReportService {
    private final IssueService issues;

    public CveReportService(IssueService issues) {
        this.issues = issues;
    }

    public record Row(long issueId, String project, String cveId, String component, String version,
                      String assignee, String priority, String deadline, boolean overdue, String status) {
        static Row from(Issue issue, LocalDate today) {
            Issue.CveDetails cve = issue.getCveDetails();
            LocalDate due = issue.getDeadline();
            return new Row(issue.getId(), issue.getProject().getName(), cve.cveId(), cve.component(),
                    cve.affectedVersion(), issue.getAssignee() == null ? "Unassigned" : issue.getAssignee(),
                    issue.getPriority().getLabel(), due == null ? "No deadline" : due.toString(),
                    due != null && due.isBefore(today), issue.getStatus().getLabel());
        }
    }

    public List<Row> openTasks() {
        LocalDate today = LocalDate.now();
        return issues.getOpenCveTasks().stream().map(issue -> Row.from(issue, today)).toList();
    }

    public byte[] exportCsv() {
        StringBuilder csv = new StringBuilder(
                "Project,CVE ID,Component,Affected version,Assignee,Priority,Deadline,Status\r\n");
        for (Row row : openTasks()) {
            String deadline = row.deadline() + (row.overdue() ? " (Overdue)" : "");
            csv.append(Stream.of(row.project(), row.cveId(), row.component(), row.version(),
                            row.assignee(), row.priority(), deadline, row.status())
                    .map(CveReportService::quote)
                    .collect(Collectors.joining(","))).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
