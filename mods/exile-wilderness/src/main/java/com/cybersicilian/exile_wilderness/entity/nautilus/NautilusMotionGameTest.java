package com.cybersicilian.exile_wilderness.entity.nautilus;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the actual Java control calculation when the next game build is run. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class NautilusMotionGameTest {
    private NautilusMotionGameTest() {}

    @GameTest(template = "empty")
    public static void pilotDirectionAndBounds(GameTestHelper h) {
        var north = NautilusMotion.pilot(0, 0, 1, 0.2);
        var up = NautilusMotion.pilot(0, -90, 1, 0.2);
        var reverse = NautilusMotion.pilot(90, 0, -1, 0.2);
        var invalid = NautilusMotion.pilot(Double.NaN, 0, 1, 0.2);
        h.assertTrue(Math.abs(north.z() - 0.2) < 1e-9, "forward follows yaw");
        h.assertTrue(Math.abs(up.y() - 0.2) < 1e-9, "looking up ascends");
        h.assertTrue(Math.abs(reverse.x() - 0.2) < 1e-9, "reverse opposes facing");
        h.assertTrue(invalid.x() == 0 && invalid.y() == 0 && invalid.z() == 0, "invalid input cannot move");
        h.succeed();
    }
}
