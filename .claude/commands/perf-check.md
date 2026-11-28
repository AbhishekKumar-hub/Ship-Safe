---
description: Measure one optimization honestly (before vs after) and record it in PERFORMANCE.md
argument-hint: <what to measure, e.g. config cache>
---
Measure: $ARGUMENTS

Follow the measure-performance skill exactly:
1. Confirm the on/off switch exists for this optimization. If not, add it first.
2. Write or reuse a k6 script in `load-tests/`. Same data, same users, same duration for both runs.
3. Warm up, then run "off" 3 times and "on" 3 times. Use the median.
4. Report p50 / p95 / p99, requests per second, error rate, and any DB or Redis counts that matter.
5. Add an entry to `docs/PERFORMANCE.md` using the template there, including the test setup and the trade-off.
6. Never round up or guess. If results are noisy, say so.
