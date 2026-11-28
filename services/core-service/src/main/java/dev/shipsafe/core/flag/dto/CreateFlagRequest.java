package dev.shipsafe.core.flag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * variants is optional: when missing, the flag is on/off with "off" as the off variant.
 * offVariant is what users get when the flag is switched off (default: the first variant).
 */
public record CreateFlagRequest(
        @Pattern(regexp = "[a-z0-9][a-z0-9_-]{1,99}", message = "use 2-100 lowercase letters, digits, dashes or underscores") String key,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @Size(min = 2, max = 10) List<@Pattern(regexp = "[a-z0-9_-]{1,50}") String> variants,
        String offVariant) {
}
