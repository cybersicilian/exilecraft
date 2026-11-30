package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.PortalShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #9 playtest, headless: a valid obsidian frame, lit with fire, makes no Nether portal. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PortalLockoutGameTest {
    /** Clear of the barrier the empty template leaves at (1, 2, 1). */
    private static final int Z = 4;

    private PortalLockoutGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void netherPortalFramesDoNotLight(GameTestHelper helper) {
        // A 4x5 frame along X with a 2x3 opening at x 1..2, y 2..4.
        for (int x = 0; x <= 3; x++) {
            helper.setBlock(new BlockPos(x, 1, Z), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(x, 5, Z), Blocks.OBSIDIAN);
        }
        for (int y = 2; y <= 4; y++) {
            helper.setBlock(new BlockPos(0, y, Z), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(3, y, Z), Blocks.OBSIDIAN);
        }
        BlockPos inside = new BlockPos(1, 2, Z);
        PortalShape shape = new PortalShape(helper.getLevel(), helper.absolutePos(inside), Direction.Axis.X);
        helper.assertTrue(shape.isValid(), "the test frame is not a valid portal frame");
        helper.setBlock(inside, Blocks.FIRE);
        helper.runAtTickTime(5, () -> {
            for (int x = 1; x <= 2; x++) {
                for (int y = 2; y <= 4; y++) {
                    helper.assertBlockNotPresent(Blocks.NETHER_PORTAL, new BlockPos(x, y, Z));
                }
            }
            helper.succeed();
        });
    }
}
