package dev.shipsafe.core.project.dto;

import java.time.Instant;

public record ApiKeyDto(Long id, String name, String keyPrefix, boolean revoked, Instant createdAt) {
}
