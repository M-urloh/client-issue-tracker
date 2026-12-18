package com.example.clienttracker.form;

import com.example.clienttracker.model.Issue;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Keep the originating view in each link so two tabs can use different filters.
 * Queue parameters have separate names from editable fields such as assignee.
 */
public record IssueNavigation(Issue.Type queueType, Long queueProject, Issue.Status queueStatus,
                              String queueAssignee, Boolean fromReport) {

    public static IssueNavigation fromQueue(QueueFilters filters) {
        return new IssueNavigation(filters.type(), filters.projectId(), filters.status(), filters.assignee(), false);
    }

    public boolean isReport() {
        return Boolean.TRUE.equals(fromReport);
    }

    public String backPath() {
        if (isReport()) {
            return "/reports/cve";
        }
        var url = UriComponentsBuilder.fromPath("/issues");
        addFilters(url, "type", "projectId", "status", "assignee");
        return url.build().encode().toUriString();
    }

    public String detailsPath(long id) {
        return issuePath("/issues/" + id);
    }

    public String editPath(long id) {
        return issuePath("/issues/" + id + "/edit");
    }

    public String statusPath(long id) {
        return issuePath("/issues/" + id + "/status");
    }

    private String issuePath(String path) {
        var url = UriComponentsBuilder.fromPath(path);
        if (isReport()) {
            url.queryParam("fromReport", true);
        } else {
            addFilters(url, "queueType", "queueProject", "queueStatus", "queueAssignee");
        }
        return url.build().encode().toUriString();
    }

    private void addFilters(UriComponentsBuilder url, String type, String project, String status, String assignee) {
        if (queueType != null) url.queryParam(type, queueType);
        if (queueProject != null) url.queryParam(project, queueProject);
        if (queueStatus != null) url.queryParam(status, queueStatus);
        if (queueAssignee != null && !queueAssignee.isBlank()) url.queryParam(assignee, queueAssignee.strip());
    }
}
