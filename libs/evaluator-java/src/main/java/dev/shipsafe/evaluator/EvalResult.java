package dev.shipsafe.evaluator;

/** The chosen variant and why it was chosen (shown in the dashboard and useful for debugging). */
public record EvalResult(String variant, Reason reason, int ruleIndex) {

    public enum Reason { FLAG_OFF, ALLOW_LIST, RULE_MATCH, DEFAULT }

    static EvalResult of(String variant, Reason reason) {
        return new EvalResult(variant, reason, -1);
    }
}
