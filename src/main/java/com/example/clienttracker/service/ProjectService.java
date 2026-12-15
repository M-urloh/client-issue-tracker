package com.example.clienttracker.service;

import com.example.clienttracker.model.Client;
import com.example.clienttracker.model.Project;
import com.example.clienttracker.repository.ProjectRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProjectService {

    private final ClientService clientService;
    private final ProjectRepository projectRepository;

    public ProjectService(ClientService clientService,
                          ProjectRepository projectRepository) {
        this.clientService = clientService;
        this.projectRepository = projectRepository;
    }

    @Transactional
    public Project addProject(long clientId, String name) {
        Client owner = clientService.findById(clientId);

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Enter a project name.");
        }

        String cleanName = name.strip();

        if (projectRepository.existsByClient_IdAndNameIgnoreCase(
                clientId, cleanName)) {
            throw new IllegalArgumentException(
                    "This client already has a project with that name.");
        }

        return projectRepository.save(new Project(owner, cleanName));
    }

    public List<Project> getProjects() {
        return projectRepository.findAll(Sort.by("id"));
    }

    private Project lockProject(long id) {
        return projectRepository.findLockedById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "The selected project could not be found."));
    }

    @Transactional
    public void deactivateProject(long id) {
        Project project = lockProject(id);
        project.deactivate();
        projectRepository.save(project);
    }

    @Transactional
    public Project requireActiveProject(long id) {
        // Keep registration and deactivation of the same project in a defined order.
        Project project = lockProject(id);

        if (!project.isActive()) {
            throw new IllegalArgumentException("Choose an active project.");
        }

        return project;
    }
}
