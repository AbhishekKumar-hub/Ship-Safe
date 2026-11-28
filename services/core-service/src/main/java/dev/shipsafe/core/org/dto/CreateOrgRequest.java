package dev.shipsafe.core.org.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOrgRequest(@NotBlank @Size(max = 100) String name) {
}
