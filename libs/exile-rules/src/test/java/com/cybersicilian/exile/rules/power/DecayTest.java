package com.cybersicilian.exile.rules.power;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class DecayTest {
    private static final double HALF_LIFE = 72_000; // three game days

    @Test
    void nothingDecaysWhenSpentFrozenOrTimeless() {
        assertEquals(0, Decay.chancePerRandomTick(0, HALF_LIFE, 3));
        assertEquals(0, Decay.chancePerRandomTick(15, HALF_LIFE, 0));
        assertEquals(0, Decay.chancePerRandomTick(15, 0, 3));
    }

    @Test
    void theChanceIsProportionalToWhatIsLeft() {
        double one = Decay.chancePerRandomTick(1, HALF_LIFE, 3);
        assertEquals(15 * one, Decay.chancePerRandomTick(15, HALF_LIFE, 3), 1e-12);
        assertEquals(1, Decay.chancePerRandomTick(15, 10, 3)); // capped
    }

    @Test
    void aSimulatedCellHalvesInAboutOneHalfLife() {
        // Step tick by tick: a random tick lands with chance speed/4096, then one unit goes with the rule's chance.
        Random r = new Random(7);
        int runs = 400, speed = 3;
        double sumHalf = 0;
        for (int run = 0; run < runs; run++) {
            int units = 16; // 16 -> 8 is one clean halving
            long t = 0;
            while (units > 8) {
                t++;
                if (r.nextInt(Decay.SECTION_BLOCKS) < speed && r.nextDouble() < Decay.chancePerRandomTick(units, HALF_LIFE, speed)) units--;
            }
            sumHalf += t;
        }
        double mean = sumHalf / runs;
        // 16 -> 8 takes (H16 - H8) / ln 2 half-lives, which is about 0.96
        double want = HALF_LIFE * (Decay.expectedLifeTicks(16, 1) - Decay.expectedLifeTicks(8, 1));
        assertEquals(want, mean, want * 0.1);
    }

    @Test
    void aFullCellLastsAboutFiveHalfLives() {
        assertEquals(4.79, Decay.expectedLifeTicks(15, HALF_LIFE) / HALF_LIFE, 0.01);
    }
}
