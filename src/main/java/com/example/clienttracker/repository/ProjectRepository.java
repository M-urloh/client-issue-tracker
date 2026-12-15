package com.example.clienttracker.repository;

import com.example.clienttracker.model.Project;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findLockedById(long id);

    boolean existsByClient_IdAndNameIgnoreCase(long clientId, String name);
}
