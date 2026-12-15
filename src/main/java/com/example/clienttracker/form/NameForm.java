package com.example.clienttracker.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NameForm(
        @NotBlank(message = "Enter a name.") @Size(max = 255) String name) {
}
