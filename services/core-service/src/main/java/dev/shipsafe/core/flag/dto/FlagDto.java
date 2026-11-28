package dev.shipsafe.core.flag.dto;

import java.util.List;

public record FlagDto(Long id, Long projectId, String key, String name, String description, List<String> variants) {
}
