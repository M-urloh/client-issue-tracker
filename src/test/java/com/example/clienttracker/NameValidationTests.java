package com.example.clienttracker;

import com.example.clienttracker.exception.InvalidFieldException;
import com.example.clienttracker.model.Client;
import com.example.clienttracker.model.Project;
import com.example.clienttracker.repository.ClientRepository;
import com.example.clienttracker.repository.ProjectRepository;
import com.example.clienttracker.service.ClientService;
import com.example.clienttracker.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NameValidationTests {
    private final ClientRepository clients = mock(ClientRepository.class);
    private final ClientService service = new ClientService(clients);

    @Test
    void clientNameTakenBetweenCheckAndInsertReturnsAFieldError() {
        when(clients.saveAndFlush(any(Client.class))).thenThrow(databaseError("23505"));
        assertThatThrownBy(() -> service.addClient("North"))
                .isInstanceOf(InvalidFieldException.class).hasMessageContaining("already exists")
                .extracting("field").isEqualTo("name");
    }

    @Test
    void projectNameTakenBetweenCheckAndRenameReturnsAFieldError() {
        var projects = mock(ProjectRepository.class);
        var project = new Project(3, new Client(1, "Client"), "Old");
        when(projects.findLockedById(3L)).thenReturn(Optional.of(project));
        when(projects.saveAndFlush(project)).thenThrow(databaseError("23505"));
        assertThatThrownBy(() -> new ProjectService(service, projects).renameProject(3, "North"))
                .isInstanceOf(InvalidFieldException.class).hasMessageContaining("already has a project")
                .extracting("field").isEqualTo("name");
    }

    @Test
    void otherDatabaseErrorsAreNotReportedAsDuplicates() {
        var failure = databaseError("23502");
        when(clients.saveAndFlush(any(Client.class))).thenThrow(failure);
        assertThatThrownBy(() -> service.addClient("North")).isSameAs(failure);
    }

    private DataIntegrityViolationException databaseError(String sqlState) {
        return new DataIntegrityViolationException("Write failed", new SQLException("Constraint", sqlState));
    }
}
