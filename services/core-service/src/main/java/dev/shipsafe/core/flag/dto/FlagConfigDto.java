package dev.shipsafe.core.flag.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** version is what the client sends back in the If-Match header when it saves. */
public record FlagConfigDto(
        Long id,
        Long environmentId,
        boolean enabled,
        String defaultVariant,
        String offVariant,
        Map<String, String> allowList,
        List<RuleDto> rules,
        long version,
        Instant updatedAt) {
}
