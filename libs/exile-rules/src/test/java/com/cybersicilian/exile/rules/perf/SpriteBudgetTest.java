package com.cybersicilian.exile.rules.perf;

import com.cybersicilian.exile.rules.perf.SpriteBudget.Coverage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpriteBudgetTest {
    private final SpriteBudget budget = new SpriteBudget(256, 32, 2);

    @Test void staticSpritesKeepTheirShapeAndSmallDetails() {
        assertEquals(0, budget.reductions(16, 16, 16, 16));
        assertEquals(0, budget.reductions(32, 32, 32, 32));
        assertEquals(3, budget.reductions(2048, 2048, 2048, 2048));
        assertEquals(4, budget.reductions(2560, 2560, 2560, 2560));
        assertEquals(2, budget.reductions(512, 512, 512, 512));
        assertEquals(1, budget.reductions(64, 64, 64, 64));
        assertEquals(1, budget.reductions(256, 64, 256, 64));
        assertEquals(0, budget.reductions(512, 16, 512, 16));
        assertEquals(0, budget.reductions(113, 128, 113, 128));
        assertEquals(1, budget.reductions(146, 128, 146, 128));
        assertEquals(1, budget.reductions(1542, 822, 1542, 822));
    }

    @Test void sheetsAreNeverTreatedAsSingleFrames() {
        assertEquals(0, budget.reductions(128, 1024, 128, 128));
        assertEquals(0, budget.reductions(512, 512, 128, 128));
        assertEquals(0, budget.reductions(512, 128, 128, 128));
    }

    @Test void invalidLimitsCannotStartAnUnboundedLoop() {
        assertThrows(IllegalArgumentException.class, () -> new SpriteBudget(0, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> new SpriteBudget(8, 16, 0));
    }

    @Test void thinCutoutsAndSparseOverlaysSurviveEveryStep() {
        var chest = new Coverage(4096, 54, 54, 0);
        assertFalse(new Coverage(1024, 0, 0, 0).preserves(chest, true));
        var lava = new Coverage(65536, 3072, 3072, 3072);
        assertFalse(new Coverage(4096, 1024, 1024, 0).preserves(lava, false));
        assertTrue(new Coverage(4096, 192, 192, 192).preserves(lava, true));
        assertTrue(new Coverage(1024, 14, 10, 0).preserves(chest, true));
        assertFalse(new Coverage(1024, 14, 9, 0).preserves(chest, true));
        assertFalse(new Coverage(1024, 30, 30, 0).preserves(chest, true));
        assertTrue(new Coverage(1024, 30, 30, 0).preserves(chest, false));
        assertThrows(IllegalArgumentException.class, () -> new Coverage(32, 34, 30, 12));
    }
}
