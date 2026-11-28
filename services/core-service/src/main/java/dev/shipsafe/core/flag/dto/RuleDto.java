package dev.shipsafe.core.flag.dto;

import jakarta.validation.constraints.NotNull;

public record RuleDto(@NotNull ConditionDto when, @NotNull ServeDto serve) {
}
