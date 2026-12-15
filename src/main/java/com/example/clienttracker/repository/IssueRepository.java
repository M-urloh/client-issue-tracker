package com.example.clienttracker.repository;

import com.example.clienttracker.model.Issue;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    @Override
    @EntityGraph(attributePaths = {"project.client", "statusHistory"})
    Optional<Issue> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Issue i where i.id = :id")
    Optional<Issue> findForUpdate(@Param("id") long id);

    boolean existsByProject_IdAndCveDetails_CveIdAndCveDetails_ComponentIgnoreCase(
            long projectId, String cveId, String component);

    @EntityGraph(attributePaths = "project.client")
    @Query("""
            select i from Issue i
            where (:type is null or i.type = :type)
              and (:projectId is null or i.project.id = :projectId)
              and ((:status is null and i.status not in (COMPLETED, RESOLVED)) or i.status = :status)
              and (:assignee is null or i.assignee = :assignee)
            order by i.updatedAt desc, i.id
            """)
    List<Issue> findWorkQueue(@Param("type") Issue.Type type, @Param("projectId") Long projectId,
            @Param("status") Issue.Status status, @Param("assignee") String assignee);

    @EntityGraph(attributePaths = "project.client")
    @Query("""
            select i from Issue i
            where i.type = CVE_TASK and i.status <> COMPLETED
            order by i.deadline asc nulls last, i.id
            """)
    List<Issue> findOpenCveTasks();
}
