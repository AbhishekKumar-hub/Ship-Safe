package dev.shipsafe.core.auth.dto;

/** The refresh token is not in the body. It travels in an httpOnly cookie. */
public record AccessTokenResponse(String accessToken, long expiresInSeconds) {
}
