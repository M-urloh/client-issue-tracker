package com.example.clienttracker.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ProjectForm(
        @NotNull(message = "Choose a client.") @Positive Long clientId,
        @NotBlank(message = "Enter a project name.") @Size(max = 255) String name) {
}
