package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class BelugaGameTest {
    private BelugaGameTest() {}

    @GameTest(template = "empty")
    public static void boatDestinationRequiresClearWater(GameTestHelper h) {
        BlockPos boat = new BlockPos(3, 4, 3);
        h.assertTrue(SeaVerbs.belugaBoatWater(h.getLevel(), h.absolutePos(boat)) == null, "dry boat has no target");
        h.setBlock(boat.below(), Blocks.WATER);
        h.assertTrue(h.absolutePos(boat.below()).equals(SeaVerbs.belugaBoatWater(h.getLevel(), h.absolutePos(boat))), "shallow water is usable");
        h.setBlock(boat.below(2), Blocks.WATER);
        h.assertTrue(h.absolutePos(boat.below(2)).equals(SeaVerbs.belugaBoatWater(h.getLevel(), h.absolutePos(boat))), "deeper water is preferred");
        h.setBlock(boat.below(), Blocks.STONE);
        h.setBlock(boat.below(2), Blocks.STONE);
        h.assertTrue(SeaVerbs.belugaBoatWater(h.getLevel(), h.absolutePos(boat)) == null, "solid bottom is not a target");
        h.succeed();
    }
}
