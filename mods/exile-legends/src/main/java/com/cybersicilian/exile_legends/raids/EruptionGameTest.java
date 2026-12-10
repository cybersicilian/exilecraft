package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Burrowers erupt (biters played for horror, #1327): an eruption comes up through earth with room above it, never
 * through a built floor or under a roof. MineTorio's concrete is checked in game (#1327), as GameTests run without it.
 * Written, not run (the game-slot hold). Roofless ({@code skyAccess}): the barrier ceiling over a roofed GameTest is
 * the top of every column, so earth under it read as roofed (#1985, #1995).
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EruptionGameTest {
    private EruptionGameTest() {}

    @GameTest(template = "empty", skyAccess = true)
    public static void anEruptionComesUpThroughEarthOnly(GameTestHelper h) {
        BlockPos earth = new BlockPos(0, 1, 0), planks = new BlockPos(2, 1, 0), roofed = new BlockPos(0, 1, 2);
        h.setBlock(earth, Blocks.DIRT);
        h.setBlock(planks, Blocks.OAK_PLANKS);
        h.setBlock(roofed, Blocks.DIRT);
        h.setBlock(roofed.above(2), Blocks.OAK_PLANKS);
        for (BlockPos p : new BlockPos[] {earth.above(), earth.above(2), planks.above(), planks.above(2), roofed.above()}) {
            h.setBlock(p, Blocks.AIR); // the template's barrier walls stand at x 2 and z 2 (#1995)
        }
        BlockPos e = h.absolutePos(earth), p = h.absolutePos(planks), r = h.absolutePos(roofed);
        h.assertTrue(Eruptions.open(h.getLevel(), e.getX(), e.getZ()), "earth with room above is open");
        h.assertFalse(Eruptions.open(h.getLevel(), p.getX(), p.getZ()), "a plank floor is built, not earth");
        h.assertFalse(Eruptions.open(h.getLevel(), r.getX(), r.getZ()), "under a roof the top is the roof");
        h.succeed();
    }
}
