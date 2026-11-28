package dev.shipsafe.core.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateProjectRequest(
        @NotBlank @Size(max = 100) String name,
        @Pattern(regexp = "[a-z0-9-]{2,40}", message = "use 2-40 lowercase letters, digits or dashes") String key) {
}
