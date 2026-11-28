package dev.shipsafe.core.sdk.dto;

import dev.shipsafe.core.flag.dto.RuleDto;
import java.util.List;
import java.util.Map;

/** One flag as the SDK needs it to decide a variant on its own, without calling the server again. */
public record SdkFlagDto(
        String key,
        boolean enabled,
        String defaultVariant,
        String offVariant,
        String salt,
        Map<String, String> allowList,
        List<RuleDto> rules,
        long version) {
}
