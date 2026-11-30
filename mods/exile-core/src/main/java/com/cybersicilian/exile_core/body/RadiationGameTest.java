package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #875: the line between a radiation source and a player counts its walls in the world: stone is one ordinary wall,
 * concrete (in {@code #exile_core:radiation_shielding} through {@code #c:concretes}) and water are dense, air is
 * nothing, and the source's own block never shields itself.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RadiationGameTest {
    private RadiationGameTest() {}

    /** Walls between a player's spot at (1, 2, 1) and the source, as {ordinary, dense}. */
    private static int[] walls(GameTestHelper helper, BlockPos source) {
        Vec3 from = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        BlockPos src = helper.absolutePos(source);
        return RadiationDose.walls(helper.getLevel(), from, Vec3.atCenterOf(src), src);
    }

    @GameTest(template = "empty")
    public static void wallsOnTheLineOfSight(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 2, 5);
        helper.setBlock(source, Blocks.IRON_BLOCK);
        // The line runs past the 3x1x1 template, so clear it: neighbouring tests may have built there.
        for (int z = 1; z < 5; z++) helper.setBlock(new BlockPos(1, 2, z), Blocks.AIR);
        int[] open = walls(helper, source);
        helper.assertTrue(open[0] == 0 && open[1] == 0, "open air: no walls, got " + open[0] + "," + open[1]);
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.STONE);
        int[] stone = walls(helper, source);
        helper.assertTrue(stone[0] == 1 && stone[1] == 0, "one stone wall, got " + stone[0] + "," + stone[1]);
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.WHITE_CONCRETE);
        int[] concrete = walls(helper, source);
        helper.assertTrue(concrete[0] == 0 && concrete[1] == 1, "concrete shields, got " + concrete[0] + "," + concrete[1]);
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.WATER);
        int[] water = walls(helper, source);
        helper.assertTrue(water[0] == 0 && water[1] == 1, "water shields, got " + water[0] + "," + water[1]);
        helper.succeed();
    }
}
