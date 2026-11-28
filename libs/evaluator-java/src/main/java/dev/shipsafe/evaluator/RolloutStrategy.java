package dev.shipsafe.evaluator;

import java.util.List;

/**
 * What a matching rule serves (Strategy pattern): one fixed variant to everyone,
 * or a percentage split decided by the user's bucket.
 */
public sealed interface RolloutStrategy permits RolloutStrategy.Fixed, RolloutStrategy.Percentage {

    /** @param bucket the user's bucket, 0..9999 */
    String pick(int bucket);

    /** Everyone who matches the rule gets the same variant. */
    record Fixed(String variant) implements RolloutStrategy {
        public String pick(int bucket) {
            return variant;
        }
    }

    /**
     * Percentage split, e.g. treatment 20, control 80. Order matters and never changes:
     * treatment owns buckets 0..1999, control 2000..9999. Raising treatment to 30 only
     * adds buckets 2000..2999, so nobody who already had treatment loses it.
     */
    record Percentage(List<Allocation> allocations) implements RolloutStrategy {
        public Percentage {
            int total = allocations.stream().mapToInt(Allocation::percent).sum();
            if (total != 100) {
                throw new IllegalArgumentException("Percentages must add up to 100, got " + total);
            }
        }

        public String pick(int bucket) {
            int upper = 0;
            for (Allocation a : allocations) {
                upper += a.percent() * 100; // percent -> buckets out of 10000
                if (bucket < upper) {
                    return a.variant();
                }
            }
            return allocations.get(allocations.size() - 1).variant(); // unreachable when total is 100
        }
    }

    record Allocation(String variant, int percent) {
        public Allocation {
            if (percent < 0 || percent > 100) {
                throw new IllegalArgumentException("Percent must be 0..100, got " + percent);
            }
        }
    }
}
