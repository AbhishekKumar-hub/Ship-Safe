package dev.shipsafe.core.project.dto;

import java.util.List;

public record ProjectDto(Long id, String name, String key, List<EnvironmentDto> environments) {
}
