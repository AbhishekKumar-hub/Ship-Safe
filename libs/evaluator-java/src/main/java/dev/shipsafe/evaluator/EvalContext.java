package dev.shipsafe.evaluator;

import java.util.Map;

/** The user being evaluated: a stable id plus attributes like country or plan. */
public record EvalContext(String userId, Map<String, Object> attributes) {
    public EvalContext {
        attributes = attributes == null ? Map.of() : attributes;
    }
}
