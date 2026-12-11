package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.glowbulb.GlowbulbBushBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The glowbulb (#1059): picking a ripe plant gives bulbs and sets it back to grow again. */
@GameTestHolder(ExileScp.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GlowbulbGameTest {
    private GlowbulbGameTest() {}

    @GameTest(template = "specimen_cell")
    public static void pickingARipeGlowbulbGivesBulbsAndRegrows(GameTestHelper h) {
        CarbuncleGameTest.clear(h, 12);
        BlockPos soil = new BlockPos(1, 0, 1), plant = soil.above();
        h.setBlock(soil, Blocks.DIRT);
        h.setBlock(plant, ScpRegistry.GLOWBULB_BUSH.get().defaultBlockState().setValue(GlowbulbBushBlock.AGE, 3));
        h.useBlock(plant);
        h.succeedWhen(() -> {
            h.assertBlockProperty(plant, GlowbulbBushBlock.AGE, 1);
            h.assertItemEntityPresent(ScpRegistry.GLOWBULB.get(), plant, 2.0);
        });
    }
}
