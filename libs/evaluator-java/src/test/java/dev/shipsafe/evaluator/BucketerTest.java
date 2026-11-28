package dev.shipsafe.evaluator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class BucketerTest {

    private static final int USERS = 1_000_000;

    private final RolloutStrategy twentyPercent = split(20);

    @Test
    void matchesSharedTestVectors() throws Exception {
        // The same CSV is used by the JS SDK tests, so Java and JS always agree on buckets.
        try (var in = getClass().getResourceAsStream("/bucketing-vectors.csv");
             var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            List<String> lines = reader.lines().skip(1).filter(l -> !l.isBlank()).toList();
            for (String line : lines) {
                String[] p = line.split(",");
                assertEquals(Integer.parseInt(p[3]), Bucketer.bucket(p[0], p[1], p[2]), "vector: " + line);
            }
        }
    }

    @Test
    void sameUserAlwaysGetsSameBucket() {
        for (int i = 0; i < 10_000; i++) {
            String user = "user-" + i;
            assertEquals(Bucketer.bucket("new-checkout", "a91f", user), Bucketer.bucket("new-checkout", "a91f", user));
        }
    }

    @Test
    void millionUsersSplitWithinHalfAPercent() {
        int treatment = 0;
        for (int i = 0; i < USERS; i++) {
            if (twentyPercent.pick(Bucketer.bucket("new-checkout", "a91f", "user-" + i)).equals("treatment")) {
                treatment++;
            }
        }
        double share = treatment * 100.0 / USERS;
        assertTrue(Math.abs(share - 20) < 0.5, "treatment share was " + share + "%");
    }

    @Test
    void raisingRolloutNeverRemovesExistingUsers() {
        RolloutStrategy thirtyPercent = split(30);
        for (int i = 0; i < USERS; i++) {
            int bucket = Bucketer.bucket("new-checkout", "a91f", "user-" + i);
            if (twentyPercent.pick(bucket).equals("treatment")) {
                assertEquals("treatment", thirtyPercent.pick(bucket), "user-" + i + " lost the feature");
            }
        }
    }

    private static RolloutStrategy split(int treatmentPercent) {
        return new RolloutStrategy.Percentage(List.of(
                new RolloutStrategy.Allocation("treatment", treatmentPercent),
                new RolloutStrategy.Allocation("control", 100 - treatmentPercent)));
    }
}
