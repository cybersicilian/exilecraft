package com.cybersicilian.exile_wilderness.entity.drift;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Negative runtime checks; a Fathom integration test must exercise loaded water and actual obstacles. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class DriftWaterGameTest {
    private DriftWaterGameTest() {}

    @GameTest(template = "empty")
    public static void rejectsWrongDimensionAndInvalidSweeps(GameTestHelper h) {
        var level = h.getLevel();
        h.assertFalse(DriftWater.clear(level, 0, -100, 0), "ordinary dimensions cannot host Drift houses");
        var zero = new DriftRoute.Point  (0, -100, 0);
        h.assertFalse(DriftWater.swept(level, zero, new DriftRoute.Point(1, -100, 0)), "oversized step rejected");
        h.assertFalse(DriftWater.swept(level, zero, new DriftRoute.Point(Double.NaN, -100, 0)), "NaN rejected");
        h.assertFalse(DriftWater.swept(level, new DriftRoute.Point(1e30, -100, 0),
                new DriftRoute.Point(1e30, -100, 0)), "unrepresentable coordinate rejected");
        h.succeed();
    }
}
