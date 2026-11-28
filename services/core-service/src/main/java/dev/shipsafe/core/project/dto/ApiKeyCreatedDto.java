package dev.shipsafe.core.project.dto;

/** Returned only once, when the key is created. key is the full secret. */
public record ApiKeyCreatedDto(Long id, String name, String key, String keyPrefix) {
}
