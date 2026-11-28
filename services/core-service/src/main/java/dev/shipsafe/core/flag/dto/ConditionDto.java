package dev.shipsafe.core.flag.dto;

import dev.shipsafe.evaluator.Operator;
import java.util.List;

/**
 * JSON shape of a targeting condition. type is "attribute" (uses name, op, value),
 * "all" (AND of children) or "any" (OR of children).
 */
public record ConditionDto(String type, String name, Operator op, Object value, List<ConditionDto> children) {
}
