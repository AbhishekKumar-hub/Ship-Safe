package dev.shipsafe.core.flag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.shipsafe.core.flag.dto.ConditionDto;
import dev.shipsafe.core.flag.dto.RuleDto;
import dev.shipsafe.core.flag.dto.ServeDto;
import dev.shipsafe.evaluator.Bucketer;
import dev.shipsafe.evaluator.EvalContext;
import dev.shipsafe.evaluator.EvalResult;
import dev.shipsafe.evaluator.FlagEvaluator;
import dev.shipsafe.evaluator.Operator;
import dev.shipsafe.evaluator.RolloutStrategy.Allocation;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RuleConverterTest {

    static final List<String> VARIANTS = List.of("on", "off");

    static ConditionDto attr(String name, Operator op, Object value) {
        return new ConditionDto("attribute", name, op, value, null);
    }

    @Test
    void convertedRulesWorkInTheEvaluator() {
        // 100% on for premium users in India or US
        ConditionDto when = new ConditionDto("all", null, null, null, List.of(
                attr("plan", Operator.EQ, "premium"),
                new ConditionDto("any", null, null, null, List.of(
                        attr("country", Operator.EQ, "IN"), attr("country", Operator.EQ, "US")))));
        var rules = RuleConverter.toRules(List.of(new RuleDto(when, new ServeDto("on", null))), VARIANTS);
        var config = new dev.shipsafe.evaluator.FlagConfig("f", true, "off", "off", "salt", Map.of(), rules, 0);
        FlagEvaluator evaluator = new FlagEvaluator();

        assertEquals("on", evaluator.evaluate(config, new EvalContext("u1", Map.of("plan", "premium", "country", "IN"))).variant());
        assertEquals("off", evaluator.evaluate(config, new EvalContext("u1", Map.of("plan", "premium", "country", "FR"))).variant());
        assertEquals("off", evaluator.evaluate(config, new EvalContext("u1", Map.of("plan", "free", "country", "IN"))).variant());
    }

    @Test
    void percentageSplitUsesTheLibraryBucketer() {
        var split = new ServeDto(null, List.of(new Allocation("on", 20), new Allocation("off", 80)));
        var rules = RuleConverter.toRules(List.of(new RuleDto(new ConditionDto("all", null, null, null, List.of()), split)), VARIANTS);
        var config = new dev.shipsafe.evaluator.FlagConfig("f", true, "off", "off", "salt", Map.of(), rules, 0);

        EvalResult result = new FlagEvaluator().evaluate(config, new EvalContext("user-42", Map.of()));

        String expected = Bucketer.bucket("f", "salt", "user-42") < 2000 ? "on" : "off";
        assertEquals(expected, result.variant());
    }

    @Test
    void splitThatDoesNotAddUpTo100IsRejectedByTheLibrary() {
        var split = new ServeDto(null, List.of(new Allocation("on", 50), new Allocation("off", 40)));
        var rule = new RuleDto(attr("plan", Operator.EQ, "x"), split);

        assertThrows(IllegalArgumentException.class, () -> RuleConverter.toRules(List.of(rule), VARIANTS));
    }

    @Test
    void ruleWithUnknownVariantIsRejected() {
        var rule = new RuleDto(attr("plan", Operator.EQ, "x"), new ServeDto("blue", null));

        assertThrows(IllegalArgumentException.class, () -> RuleConverter.toRules(List.of(rule), VARIANTS));
    }

    @Test
    void ruleMustServeExactlyOneThing() {
        var both = new RuleDto(attr("a", Operator.EQ, "x"), new ServeDto("on", List.of(new Allocation("on", 100))));
        var none = new RuleDto(attr("a", Operator.EQ, "x"), new ServeDto(null, null));

        assertThrows(IllegalArgumentException.class, () -> RuleConverter.toRules(List.of(both), VARIANTS));
        assertThrows(IllegalArgumentException.class, () -> RuleConverter.toRules(List.of(none), VARIANTS));
    }

    @Test
    void badConditionsAreRejected() {
        var serve = new ServeDto("on", null);

        assertThrows(IllegalArgumentException.class, () -> RuleConverter.toRules(
                List.of(new RuleDto(new ConditionDto("nope", null, null, null, null), serve)), VARIANTS));
        assertThrows(IllegalArgumentException.class, () -> RuleConverter.toRules(
                List.of(new RuleDto(new ConditionDto("attribute", "plan", null, "x", null), serve)), VARIANTS));
        assertThrows(IllegalArgumentException.class, () -> RuleConverter.toRules(
                List.of(new RuleDto(new ConditionDto("all", null, null, null, null), serve)), VARIANTS));
    }
}
