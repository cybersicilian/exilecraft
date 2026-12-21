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
public final class HorseshoeCrabGameTest {
    private HorseshoeCrabGameTest() {}

    @GameTest(template = "empty")
    public static void springTidesAndBeach(GameTestHelper h) {
        for (int phase = 0; phase < 8; phase++) {
            h.assertTrue(HorseshoeShore.spawningNight(true, phase) == (phase == 0 || phase == 4),
                    "only full and new moons are spawning nights");
            h.assertFalse(HorseshoeShore.spawningNight(false, phase), "daytime is never a spawning night");
        }
        BlockPos sand = new BlockPos(2, 1, 2);
        h.setBlock(sand, Blocks.SAND);
        BlockPos shore = h.absolutePos(sand.above());
        h.assertFalse(HorseshoeShore.isBeach(h.getLevel(), shore), "inland sand is not a beach");
        h.setBlock(sand.east().above(), Blocks.WATER);
        h.assertTrue(HorseshoeShore.isBeach(h.getLevel(), shore), "sand beside water is a beach");
        h.setBlock(sand.above(), Blocks.STONE);
        h.assertFalse(HorseshoeShore.isBeach(h.getLevel(), shore), "blocked sand is not a beach");
        h.succeed();
    }
}
