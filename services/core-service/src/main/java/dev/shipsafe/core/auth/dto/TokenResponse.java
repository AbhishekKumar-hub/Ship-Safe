package dev.shipsafe.core.auth.dto;

public record TokenResponse(String accessToken, String refreshToken, long expiresInSeconds) {
}
