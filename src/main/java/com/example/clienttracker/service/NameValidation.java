package com.example.clienttracker.service;

import com.example.clienttracker.exception.InvalidFieldException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;

import java.sql.SQLException;

final class NameValidation {
    private NameValidation() {
    }

    static String required(String name, String kind) {
        if (name == null || name.isBlank()) {
            throw new InvalidFieldException("name", "Enter a " + kind + " name.");
        }
        return name.strip();
    }

    static <T> T saveUnique(JpaRepository<T, Long> repository, T entity, String duplicateMessage) {
        // A concurrent request can claim the name after the service's initial check.
        // Flush here so the error reaches the form before the transaction commits.
        try {
            return repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException error) {
            if (error.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new InvalidFieldException("name", duplicateMessage);
            }
            throw error;
        }
    }
}
