package dev.shipsafe.core.org.dto;

import dev.shipsafe.core.org.Role;

/** role is the caller's own role in this organization. */
public record OrgDto(Long id, String name, Role role) {
}
