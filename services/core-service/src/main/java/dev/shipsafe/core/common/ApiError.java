package dev.shipsafe.core.common;

public record ApiError(String code, String message, String traceId) {
}
