package com.example.clienttracker.controller;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.form.EditIssueForm;
import com.example.clienttracker.form.IssueNavigation;
import com.example.clienttracker.form.NewIssueForm;
import com.example.clienttracker.form.QueueFilters;
import com.example.clienttracker.form.StatusForm;
import com.example.clienttracker.model.Issue;
import com.example.clienttracker.service.IssueService;
import com.example.clienttracker.service.ProjectService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class IssueController {
    private final IssueService issues;
    private final ProjectService projects;

    public IssueController(IssueService issues, ProjectService projects) {
        this.issues = issues;
        this.projects = projects;
    }

    @GetMapping("/issues")
    public String queue(@Valid @ModelAttribute QueueFilters filters, BindingResult errors,
            Model model, HttpServletResponse response) {
        var allProjects = projects.getProjects();
        model.addAttribute("types", Issue.Type.values());
        model.addAttribute("projects", allProjects);
        model.addAttribute("statuses", Issue.Status.values());
        model.addAttribute("teamMembers", issues.getTeamMembers());
        if (!errors.hasErrors()) {
            try {
                model.addAttribute("issues", issues.getWorkQueue(filters, allProjects));
                model.addAttribute("navigation", IssueNavigation.fromQueue(filters));
                return "work-queue";
            } catch (InvalidFieldException error) {
                errors.rejectValue(error.getField(), "invalid", error.getMessage());
            }
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        model.addAttribute("issues", List.of());
        return "work-queue";
    }

    private void formOptions(Model model) {
        model.addAttribute("priorities", Issue.Priority.values());
        model.addAttribute("teamMembers", issues.getTeamMembers());
    }

    @GetMapping("/issues/new")
    public String newIssue(@ModelAttribute NewIssueForm newIssueForm, Model model) {
        formOptions(model);
        model.addAttribute("types", Issue.Type.values());
        model.addAttribute("projects", projects.getActiveProjects());
        return "new-issue";
    }

    @PostMapping("/issues")
    public String createIssue(@Valid @ModelAttribute NewIssueForm form, BindingResult errors,
            Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                Issue issue = issues.createIssue(form);
                redirect.addFlashAttribute("success", "Created " + issue.getTitle());
                return "redirect:/issues/" + issue.getId();
            } catch (InvalidFieldException error) {
                errors.rejectValue(error.getField(), "invalid", error.getMessage());
            }
        }
        return newIssue(form, model);
    }

    @GetMapping("/issues/{id}/edit")
    public String edit(@PathVariable long id, @ModelAttribute("navigation") IssueNavigation navigation,
            Model model) {
        Issue issue = issues.findById(id);
        model.addAttribute("editIssueForm", EditIssueForm.from(issue));
        return editPage(issue, model);
    }

    private String editPage(Issue issue, Model model) {
        formOptions(model);
        model.addAttribute("issue", issue);
        return "edit-issue";
    }

    @PostMapping("/issues/{id}/edit")
    public String save(@PathVariable long id, @Valid @ModelAttribute EditIssueForm form,
            BindingResult errors, @ModelAttribute("navigation") IssueNavigation navigation,
            Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                issues.editIssue(id, form);
                redirect.addFlashAttribute("success", "Changes saved.");
                return "redirect:" + navigation.detailsPath(id);
            } catch (InvalidFieldException error) {
                errors.rejectValue(error.getField(), "invalid", error.getMessage());
            }
        }
        return editPage(issues.findById(id), model);
    }

    @GetMapping("/issues/{id}")
    public String details(@PathVariable long id, @ModelAttribute("navigation") IssueNavigation navigation,
            Model model) {
        Issue issue = issues.findById(id);
        model.addAttribute("statusForm", new StatusForm(null, null, null, issue.getAssignee(), issue.getDeadline()));
        return detailsPage(issue, model);
    }

    private String detailsPage(Issue issue, Model model) {
        model.addAttribute("issue", issue);
        model.addAttribute("allowedStatuses", issues.getAllowedNextStatuses(issue));
        model.addAttribute("teamMembers", issues.getTeamMembers());
        return "issue-details";
    }

    @PostMapping("/issues/{id}/status")
    public String changeStatus(@PathVariable long id, @Valid @ModelAttribute StatusForm form,
            BindingResult errors, @ModelAttribute("navigation") IssueNavigation navigation, Model model) {
        if (!errors.hasErrors()) {
            try {
                issues.changeStatus(id, form.newStatus(), form.note(), form.restoredAt(),
                        form.assignee(), form.deadline());
                return "redirect:" + navigation.detailsPath(id);
            } catch (InvalidFieldException error) {
                errors.rejectValue(error.getField(), "invalid", error.getMessage());
            }
        }
        return detailsPage(issues.findById(id), model);
    }
}
