package dev.shipsafe.core.org.dto;

import dev.shipsafe.core.org.Role;
import java.time.Instant;

public record InviteDto(Long id, String email, Role role, Instant expiresAt) {
}
