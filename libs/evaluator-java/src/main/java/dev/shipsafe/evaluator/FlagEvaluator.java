package dev.shipsafe.evaluator;

import java.util.List;

/**
 * Decides which variant a user sees. Pure and in-memory: no network, no database.
 * Order: flag off -> allow list -> first matching rule -> default.
 */
public final class FlagEvaluator {

    public EvalResult evaluate(FlagConfig flag, EvalContext user) {
        if (!flag.enabled()) {
            return EvalResult.of(flag.offVariant(), EvalResult.Reason.FLAG_OFF);
        }

        String listed = flag.allowList() == null ? null : flag.allowList().get(user.userId());
        if (listed != null) {
            return EvalResult.of(listed, EvalResult.Reason.ALLOW_LIST);
        }

        List<FlagConfig.Rule> rules = flag.rules() == null ? List.of() : flag.rules();
        for (int i = 0; i < rules.size(); i++) {
            FlagConfig.Rule rule = rules.get(i);
            if (rule.when().matches(user.attributes())) {
                int bucket = Bucketer.bucket(flag.key(), flag.salt(), user.userId());
                return new EvalResult(rule.serve().pick(bucket), EvalResult.Reason.RULE_MATCH, i);
            }
        }

        return EvalResult.of(flag.defaultVariant(), EvalResult.Reason.DEFAULT);
    }
}
