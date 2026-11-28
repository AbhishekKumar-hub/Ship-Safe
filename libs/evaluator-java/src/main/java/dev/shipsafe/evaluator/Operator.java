package dev.shipsafe.evaluator;

import java.util.Collection;

/** Comparison used inside a targeting condition, e.g. country IN [IN, US]. */
public enum Operator {
    EQ, NEQ, IN, NOT_IN, CONTAINS, GT, LT;

    /** Returns true when the user's attribute value passes this check. A missing attribute never matches. */
    public boolean test(Object actual, Object expected) {
        if (actual == null) {
            return false;
        }
        return switch (this) {
            case EQ -> same(actual, expected);
            case NEQ -> !same(actual, expected);
            case IN -> expected instanceof Collection<?> list && list.stream().anyMatch(v -> same(actual, v));
            case NOT_IN -> expected instanceof Collection<?> list && list.stream().noneMatch(v -> same(actual, v));
            case CONTAINS -> String.valueOf(actual).contains(String.valueOf(expected));
            case GT -> number(actual) > number(expected);
            case LT -> number(actual) < number(expected);
        };
    }

    // Compare as text so "5" (from JSON) and 5 (from code) are treated the same.
    private static boolean same(Object a, Object b) {
        return b != null && String.valueOf(a).equals(String.valueOf(b));
    }

    private static double number(Object value) {
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            return Double.NaN; // NaN makes both GT and LT false
        }
    }
}
