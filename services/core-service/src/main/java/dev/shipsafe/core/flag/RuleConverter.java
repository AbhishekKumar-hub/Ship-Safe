package dev.shipsafe.core.flag;

import dev.shipsafe.core.flag.dto.ConditionDto;
import dev.shipsafe.core.flag.dto.RuleDto;
import dev.shipsafe.core.flag.dto.ServeDto;
import dev.shipsafe.evaluator.Condition;
import dev.shipsafe.evaluator.RolloutStrategy;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Turns the JSON shapes (DTOs) into the evaluator library's types. Building them is also the validation:
 * the library rejects percentages that do not add up to 100, and we reject unknown variants and bad conditions.
 * All problems are IllegalArgumentException, which the API returns as 400.
 */
final class RuleConverter {

    private RuleConverter() {
    }

    static List<dev.shipsafe.evaluator.FlagConfig.Rule> toRules(List<RuleDto> rules, Collection<String> variants) {
        return rules.stream()
                .map(r -> new dev.shipsafe.evaluator.FlagConfig.Rule(toCondition(r.when()), toStrategy(r.serve(), variants)))
                .toList();
    }

    /** The object the evaluator needs for one flag in one environment. */
    static dev.shipsafe.evaluator.FlagConfig toEvaluatorConfig(
            String flagKey, FlagConfig config, Map<String, String> allowList, List<dev.shipsafe.evaluator.FlagConfig.Rule> rules) {
        return new dev.shipsafe.evaluator.FlagConfig(flagKey, config.isEnabled(), config.getDefaultVariant(),
                config.getOffVariant(), config.getSalt(), allowList, rules, config.getVersion());
    }

    static void requireVariant(Collection<String> variants, String variant, String what) {
        if (!variants.contains(variant)) {
            throw new IllegalArgumentException(what + " '" + variant + "' is not a variant of this flag");
        }
    }

    private static Condition toCondition(ConditionDto c) {
        if (c == null || c.type() == null) {
            throw new IllegalArgumentException("Condition needs a type: attribute, all or any");
        }
        return switch (c.type()) {
            case "attribute" -> {
                if (c.name() == null || c.name().isBlank() || c.op() == null) {
                    throw new IllegalArgumentException("An attribute condition needs a name and an op");
                }
                yield new Condition.Attribute(c.name(), c.op(), c.value());
            }
            case "all" -> new Condition.AllOf(children(c));
            case "any" -> new Condition.AnyOf(children(c));
            default -> throw new IllegalArgumentException("Unknown condition type '" + c.type() + "'");
        };
    }

    private static List<Condition> children(ConditionDto c) {
        if (c.children() == null) {
            throw new IllegalArgumentException("A '" + c.type() + "' condition needs children");
        }
        return c.children().stream().map(RuleConverter::toCondition).toList();
    }

    private static RolloutStrategy toStrategy(ServeDto serve, Collection<String> variants) {
        boolean fixed = serve.variant() != null;
        boolean split = serve.split() != null && !serve.split().isEmpty();
        if (fixed == split) {
            throw new IllegalArgumentException("A rule must serve either one variant or a split, not both or none");
        }
        if (fixed) {
            requireVariant(variants, serve.variant(), "Rule variant");
            return new RolloutStrategy.Fixed(serve.variant());
        }
        serve.split().forEach(a -> requireVariant(variants, a.variant(), "Split variant"));
        return new RolloutStrategy.Percentage(serve.split());
    }
}
