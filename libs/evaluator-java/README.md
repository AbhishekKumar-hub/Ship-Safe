# evaluator-java

Pure Java rule engine used by core-service (and ported to the JS SDK).

- `FlagEvaluator` decides a variant: flag off → allow list → first matching rule → default.
- `Condition` is a small tree (`Attribute`, `AllOf`, `AnyOf`) — the Composite pattern.
- `RolloutStrategy` is `Fixed` or `Percentage` — the Strategy pattern.
- `Bucketer` gives each user a fixed bucket 0..9999 with MurmurHash3, so the same user sees the same
  variant everywhere, and raising a rollout % only adds users.

`src/test/resources/bucketing-vectors.csv` holds reference buckets. The JS SDK tests use the same file,
so Java and JavaScript always agree.

Run tests: `mvn -pl libs/evaluator-java test`
