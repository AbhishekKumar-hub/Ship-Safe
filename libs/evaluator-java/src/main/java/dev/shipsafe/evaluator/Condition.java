package dev.shipsafe.evaluator;

import java.util.List;
import java.util.Map;

/**
 * A targeting condition. Conditions form a small tree (Composite pattern):
 * AllOf / AnyOf hold children, Attribute is a leaf such as plan EQ premium.
 */
public sealed interface Condition permits Condition.Attribute, Condition.AllOf, Condition.AnyOf {

    boolean matches(Map<String, Object> attributes);

    /** Leaf: one attribute compared with one value. */
    record Attribute(String name, Operator op, Object value) implements Condition {
        public boolean matches(Map<String, Object> attributes) {
            return op.test(attributes.get(name), value);
        }
    }

    /** AND: every child must match. An empty AllOf matches everyone. */
    record AllOf(List<Condition> children) implements Condition {
        public boolean matches(Map<String, Object> attributes) {
            return children.stream().allMatch(c -> c.matches(attributes));
        }
    }

    /** OR: at least one child must match. */
    record AnyOf(List<Condition> children) implements Condition {
        public boolean matches(Map<String, Object> attributes) {
            return children.stream().anyMatch(c -> c.matches(attributes));
        }
    }
}
