package com.example.clienttracker.repository;

import com.example.clienttracker.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    boolean existsByClient_IdAndNameIgnoreCase(long clientId, String name);
}