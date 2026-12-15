package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_commons.town.Settlement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A town's day beyond its market, checked against the cases the rules crate reads too (#2324;
 * {@code libs/exile-sim/rules} {@code econ::town}), so a town the game steps and a town the database steps grow, feel
 * and settle alike. The {@code safety} cases are the crate's alone: here the rooms' share comes from the room ledger.
 */
class TownDayFixtureTest {
    static final Path FIXTURE = Path.of("../../libs/exile-rules/src/test/resources/economy/town.txt");

    @Test
    void tierMoodAndNeedsMatchTheSharedFixture() throws IOException {
        int checked = 0;
        for (String raw : Files.readAllLines(FIXTURE)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] f = line.split("\\s+");
            switch (f[0]) {
                case "tier" -> assertEquals(f[3], Tier.of(Integer.parseInt(f[1]),
                        f[2].equals("-") ? Set.of() : Set.of(f[2].split(","))).name(), line);
                case "mood" -> {
                    Needs n = new Needs();
                    n.food = num(f, 1);
                    n.home = num(f, 2);
                    n.work = num(f, 3);
                    n.safety = num(f, 4);
                    n.community = num(f, 5);
                    n.modifier = num(f, 6);
                    n.weights = new Needs.Weights(num(f, 7), num(f, 8), num(f, 9), num(f, 10), num(f, 11));
                    assertEquals(num(f, 12), n.mood(), 1e-9, line);
                }
                case "band" -> assertEquals(f[2], Mood.band(num(f, 1)).name(), line);
                case "price" -> assertEquals(num(f, 2), Mood.priceFactor(num(f, 1)), 1e-9, line);
                case "output" -> assertEquals(num(f, 2), Mood.outputFactor(num(f, 1)), 1e-9, line);
                case "food" -> assertEquals(num(f, 4), Settlement.foodScore(num(f, 1), Integer.parseInt(f[2]), num(f, 3)), 1e-9, line);
                case "smooth" -> assertEquals(num(f, 3), Settlement.smooth(num(f, 1), num(f, 2)), 1e-9, line);
                case "settle" -> assertEquals(num(f, 2), Settlement.settled(num(f, 1)), 1e-9, line);
                case "safety" -> {
                    continue;
                }
                default -> throw new AssertionError("unknown case: " + line);
            }
            checked++;
        }
        assertTrue(checked >= 55, "only " + checked + " cases");
    }

    private static double num(String[] f, int i) {
        return Double.parseDouble(f[i]);
    }
}
