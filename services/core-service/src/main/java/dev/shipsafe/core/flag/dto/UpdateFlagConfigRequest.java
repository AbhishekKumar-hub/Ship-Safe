package dev.shipsafe.core.flag.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;

/** Replaces the whole config of one environment. allowList maps userId to variant. */
public record UpdateFlagConfigRequest(
        boolean enabled,
        @NotBlank String defaultVariant,
        @NotBlank String offVariant,
        Map<String, String> allowList,
        List<@Valid RuleDto> rules) {
}
