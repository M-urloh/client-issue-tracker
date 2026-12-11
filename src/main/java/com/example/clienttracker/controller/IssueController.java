package com.example.clienttracker.controller;

import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import com.example.clienttracker.model.Issue;
import com.example.clienttracker.model.Project;
import com.example.clienttracker.service.IssueService;
import com.example.clienttracker.service.ProjectService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;

@Controller
public class IssueController {
    private final IssueService issueService;
    private final ProjectService projectService;

    public IssueController(IssueService issueService, ProjectService projectService) {
        this.issueService = issueService;
        this.projectService = projectService;
    }

    @GetMapping("/issues/new")
    public String showNewIssueForm(Model model) {
        var activeProjects = projectService.getProjects().stream()
                .filter(Project::isActive)
                .toList();

        model.addAttribute("projects", activeProjects);
        model.addAttribute("priorities", Issue.Priority.values());
        model.addAttribute("teamMembers", issueService.getTeamMembers());
        return "new-issue";
    }

    @GetMapping("/issues")
    public String showWorkQueue(
            @RequestParam(name = "type", required = false) Issue.Type type,
            @RequestParam(name = "projectId", required = false) Long projectId,
            @RequestParam(name = "status", required = false) Issue.Status status,
            @RequestParam(name = "assignee", required = false) String assignee,
            Model model) {

        model.addAttribute("issues", issueService.getWorkQueue(type, projectId, status, assignee));
        model.addAttribute("types", Issue.Type.values());
        model.addAttribute("projects", projectService.getProjects());
        model.addAttribute("selectedType", type);
        model.addAttribute("selectedProjectId", projectId);
        model.addAttribute("statuses", Issue.Status.values());
        model.addAttribute("teamMembers", issueService.getTeamMembers());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedAssignee", assignee);
        return "work-queue";
    }

    @GetMapping("/reports/cve")
    public String showCveReport(Model model) {
        model.addAttribute("cveTasks", issueService.getOpenCveTasks());
        model.addAttribute("today", LocalDate.now());
        return "cve-report";
    }

    @GetMapping("/reports/cve/export")
    public ResponseEntity<byte[]> exportCveReport() {
        StringBuilder csv = new StringBuilder();
        LocalDate today = LocalDate.now();

        csv.append("Project,CVE ID,Component,Affected version,")
                .append("Assignee,Priority,Deadline,Status\r\n");

        for (Issue issue : issueService.getOpenCveTasks()) {
            Issue.CveDetails cve = issue.getCveDetails();

            String deadline = issue.getDeadline() == null
                    ? "No deadline"
                    : issue.getDeadline().toString();

            if (issue.getDeadline() != null
                    && issue.getDeadline().isBefore(today)) {
                deadline += " (Overdue)";
            }

            String row = Stream.of(
                    issue.getProject().getName(),
                    cve.cveId(),
                    cve.component(),
                    cve.affectedVersion(),
                    issue.getAssignee() == null ? "Unassigned" : issue.getAssignee(),
                    issue.getPriority().name(),
                    deadline,
                    issue.getStatus().name())
                    .map(this::escapeCsv)
                    .collect(Collectors.joining(","));

            csv.append(row).append("\r\n");
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"cve-report.csv\"")
                .header(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8")
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String escapeCsv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    @PostMapping("/issues")
    public String createIssue(@RequestParam("projectId") long projectId,
            @RequestParam("title") String title,
            @RequestParam("description") String description,
            @RequestParam("priority") Issue.Priority priority,
            @RequestParam(name = "assignee", required = false) String assignee,
            @RequestParam(name = "deadline", required = false) LocalDate deadline,
            @RequestParam(name = "type", defaultValue = "CHANGE_REQUEST") Issue.Type type,
            @RequestParam(name = "incidentStart", required = false) LocalDateTime incidentStart,
            @RequestParam(name = "impactSummary", required = false) String impactSummary,
            @RequestParam Map<String, String> entered,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            Issue issue = switch (type) {
                case CHANGE_REQUEST -> issueService.addChangeRequest(
                        projectId, title, description, priority, assignee, deadline);
                case INCIDENT -> issueService.addIncident(
                        projectId, title, description, priority, assignee, incidentStart, impactSummary);
                case CVE_TASK -> issueService.addCveTask(
                        projectId, title, description, priority, assignee,
                        entered.get("cveId"), entered.get("component"),
                        entered.get("affectedVersion"), entered.get("advisoryLink"));
            };

            redirectAttributes.addFlashAttribute("success", "Created: " + issue.getTitle());
            return "redirect:/issues/" + issue.getId();
        } catch (IllegalArgumentException error) {
            model.addAttribute("error", error.getMessage());
            model.addAttribute("entered", entered);
            return showNewIssueForm(model);
        }
    }

    @GetMapping("/issues/{id}")
    public String showIssueDetails(@PathVariable("id") long id, Model model) {
        try {
            Issue issue = issueService.findById(id);
            model.addAttribute("issue", issue);
            model.addAttribute("allowedStatuses", issueService.getAllowedNextStatuses(issue));
            model.addAttribute("teamMembers", issueService.getTeamMembers());
            return "issue-details";
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, error.getMessage(), error);
        }
    }

    @PostMapping("/issues/{id}/status")
    public String changeIssueStatus(@PathVariable("id") long id,
            @RequestParam(name = "newStatus", required = false) Issue.Status newStatus,
            @RequestParam(name = "note", defaultValue = "") String note,
            @RequestParam(name = "restoredAt", required = false) LocalDateTime restoredAt,
            @RequestParam(name = "assignee", required = false) String assignee,
            @RequestParam(name = "deadline", required = false) LocalDate deadline,
            Model model) {
        try {
            issueService.changeStatus(id, newStatus, note, restoredAt,
                    assignee, deadline);
            return "redirect:/issues/" + id;
        } catch (IllegalArgumentException error) {
            model.addAttribute("statusError", error.getMessage());
            model.addAttribute("selectedStatus", newStatus);
            model.addAttribute("enteredNote", note);
            model.addAttribute("enteredRestoredAt", restoredAt);
            model.addAttribute("enteredAssignee", assignee);
            model.addAttribute("enteredDeadline", deadline);
            return showIssueDetails(id, model);
        }
    }
}