package dev.shipsafe.core.org.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** OWNER cannot be given by invite. */
public record CreateInviteRequest(
        @NotBlank @Email String email,
        @Pattern(regexp = "ADMIN|DEVELOPER|VIEWER", message = "must be ADMIN, DEVELOPER or VIEWER") String role) {
}
