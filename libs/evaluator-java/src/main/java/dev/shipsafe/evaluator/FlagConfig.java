package dev.shipsafe.evaluator;

import java.util.List;
import java.util.Map;

/**
 * Everything needed to decide a flag for one environment.
 *
 * @param allowList userId -> variant, checked before any rule (for testers and VIPs)
 * @param rules     checked in order; the first matching rule wins
 * @param salt      fixed per flag so buckets stay stable; changing it reshuffles everyone
 */
public record FlagConfig(
        String key,
        boolean enabled,
        String defaultVariant,
        String offVariant,
        String salt,
        Map<String, String> allowList,
        List<Rule> rules,
        long version) {

    public record Rule(Condition when, RolloutStrategy serve) {}
}
