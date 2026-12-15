package com.example.clienttracker.controller;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.form.NameForm;
import com.example.clienttracker.form.ProjectForm;
import com.example.clienttracker.service.ClientService;
import com.example.clienttracker.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class ProjectController {
    private final ClientService clients;
    private final ProjectService projects;

    public ProjectController(ClientService clients, ProjectService projects) {
        this.clients = clients;
        this.projects = projects;
    }

    @GetMapping("/projects")
    public String list(@ModelAttribute ProjectForm projectForm, Model model) {
        model.addAttribute("clients", clients.getClients());
        model.addAttribute("projects", projects.getProjects());
        return "projects";
    }

    @PostMapping("/projects")
    public String add(@Valid @ModelAttribute ProjectForm form, BindingResult errors, Model model) {
        if (!errors.hasErrors()) {
            try {
                projects.addProject(form.clientId(), form.name());
                return "redirect:/projects";
            } catch (InvalidFieldException error) {
                errors.rejectValue(error.getField(), "invalid", error.getMessage());
            }
        }
        return list(form, model);
    }

    @GetMapping("/projects/{id}/edit")
    public String edit(@PathVariable long id, Model model) {
        model.addAttribute("nameForm", new NameForm(projects.findById(id).getName()));
        return "edit-project";
    }

    @PostMapping("/projects/{id}/edit")
    public String rename(@PathVariable long id, @Valid @ModelAttribute NameForm form, BindingResult errors) {
        if (!errors.hasErrors()) {
            try {
                projects.renameProject(id, form.name());
                return "redirect:/projects";
            } catch (InvalidFieldException error) {
                errors.rejectValue(error.getField(), "invalid", error.getMessage());
            }
        }
        return "edit-project";
    }

    @PostMapping("/projects/{id}/deactivate")
    public String deactivate(@PathVariable long id) {
        projects.deactivateProject(id);
        return "redirect:/projects";
    }

    @PostMapping("/projects/{id}/reactivate")
    public String reactivate(@PathVariable long id) {
        projects.reactivateProject(id);
        return "redirect:/projects";
    }
}
