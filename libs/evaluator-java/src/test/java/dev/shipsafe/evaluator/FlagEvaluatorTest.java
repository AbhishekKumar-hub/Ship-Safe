package dev.shipsafe.evaluator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FlagEvaluatorTest {

    private final FlagEvaluator evaluator = new FlagEvaluator();

    // Rule: country IN [IN, US] AND plan = premium -> treatment
    private final FlagConfig.Rule premiumInIndiaOrUs = new FlagConfig.Rule(
            new Condition.AllOf(List.of(
                    new Condition.Attribute("country", Operator.IN, List.of("IN", "US")),
                    new Condition.Attribute("plan", Operator.EQ, "premium"))),
            new RolloutStrategy.Fixed("treatment"));

    @Test
    void matchingUserGetsRuleVariant() {
        EvalResult result = evaluator.evaluate(flag(true), user("u1", "IN", "premium"));
        assertEquals("treatment", result.variant());
        assertEquals(EvalResult.Reason.RULE_MATCH, result.reason());
        assertEquals(0, result.ruleIndex());
    }

    @Test
    void nonMatchingUserGetsDefault() {
        EvalResult result = evaluator.evaluate(flag(true), user("u2", "IN", "free"));
        assertEquals("control", result.variant());
        assertEquals(EvalResult.Reason.DEFAULT, result.reason());
    }

    @Test
    void allowListWinsBeforeRules() {
        EvalResult result = evaluator.evaluate(flag(true), new EvalContext("qa-1", Map.of()));
        assertEquals("treatment", result.variant());
        assertEquals(EvalResult.Reason.ALLOW_LIST, result.reason());
    }

    @Test
    void disabledFlagAlwaysReturnsOffVariant() {
        EvalResult result = evaluator.evaluate(flag(false), user("qa-1", "IN", "premium"));
        assertEquals("control", result.variant());
        assertEquals(EvalResult.Reason.FLAG_OFF, result.reason());
    }

    @Test
    void anyOfMatchesWhenOneChildMatches() {
        Condition indiaOrBeta = new Condition.AnyOf(List.of(
                new Condition.Attribute("country", Operator.EQ, "IN"),
                new Condition.Attribute("beta", Operator.EQ, true)));
        assertTrue(indiaOrBeta.matches(Map.of("country", "US", "beta", "true")));
        assertFalse(indiaOrBeta.matches(Map.of("country", "US")));
    }

    @Test
    void operatorsHandleNumbersTextAndMissingValues() {
        assertTrue(Operator.GT.test("7", 5));
        assertTrue(Operator.LT.test(3, "5"));
        assertFalse(Operator.GT.test("abc", 5));
        assertTrue(Operator.NOT_IN.test("FR", List.of("IN", "US")));
        assertTrue(Operator.CONTAINS.test("abhishek@prism.com", "@prism.com"));
        assertFalse(Operator.EQ.test(null, "premium"));
        assertFalse(Operator.NEQ.test(null, "premium")); // missing attribute never matches
    }

    @Test
    void percentagesMustAddUpTo100() {
        assertThrows(IllegalArgumentException.class, () -> new RolloutStrategy.Percentage(
                List.of(new RolloutStrategy.Allocation("treatment", 50))));
    }

    private FlagConfig flag(boolean enabled) {
        return new FlagConfig("new-checkout", enabled, "control", "control", "a91f",
                Map.of("qa-1", "treatment"), List.of(premiumInIndiaOrUs), 1);
    }

    private static EvalContext user(String id, String country, String plan) {
        return new EvalContext(id, Map.of("country", country, "plan", plan));
    }
}
