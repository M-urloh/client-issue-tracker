package com.example.clienttracker.service;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.exception.ObjectNotFoundException;
import com.example.clienttracker.model.Client;
import com.example.clienttracker.model.Project;
import com.example.clienttracker.repository.ProjectRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProjectService {
    private static final String DUPLICATE = "This client already has a project with that name.";

    private final ClientService clientService;
    private final ProjectRepository projectRepository;

    public ProjectService(ClientService clientService, ProjectRepository projectRepository) {
        this.clientService = clientService;
        this.projectRepository = projectRepository;
    }

    @Transactional
    public Project addProject(long clientId, String name) {
        Client owner;
        try {
            owner = clientService.findById(clientId);
        } catch (ObjectNotFoundException missing) {
            throw new InvalidFieldException("clientId", "Choose an existing client.");
        }
        Project project = new Project(owner, uniqueName(clientId, name, 0));
        return NameValidation.saveUnique(projectRepository, project, DUPLICATE);
    }

    @Transactional
    public void renameProject(long id, String name) {
        Project project = lockProject(id);
        project.rename(uniqueName(project.getClient().getId(), name, id));
        NameValidation.saveUnique(projectRepository, project, DUPLICATE);
    }

    private String uniqueName(long clientId, String name, long excludedId) {
        String cleanName = NameValidation.required(name, "project");
        if (projectRepository.existsByClient_IdAndNameIgnoreCaseAndIdNot(clientId, cleanName, excludedId)) {
            throw new InvalidFieldException("name", DUPLICATE);
        }
        return cleanName;
    }

    public List<Project> getProjects() {
        return projectRepository.findAll(Sort.by("id"));
    }

    public List<Project> getActiveProjects() {
        return projectRepository.findByActiveTrueOrderById();
    }

    public Project findById(long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ObjectNotFoundException("Project", id));
    }

    private Project lockProject(long id) {
        return projectRepository.findLockedById(id)
                .orElseThrow(() -> new ObjectNotFoundException("Project", id));
    }

    @Transactional
    public void deactivateProject(long id) {
        lockProject(id).deactivate();
    }

    @Transactional
    public void reactivateProject(long id) {
        lockProject(id).reactivate();
    }

    @Transactional
    public Project requireActiveProject(long id) {
        // Serialize registration and deactivation of the same project.
        Project project = projectRepository.findLockedById(id)
                .orElseThrow(() -> new InvalidFieldException("projectId", "Choose an existing project."));
        if (!project.isActive()) {
            throw new InvalidFieldException("projectId", "Choose an active project.");
        }
        return project;
    }
}
