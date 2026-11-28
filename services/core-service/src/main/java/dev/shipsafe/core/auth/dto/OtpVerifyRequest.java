package dev.shipsafe.core.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpVerifyRequest(
        @NotBlank @Email String email,
        @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String code) {
}
