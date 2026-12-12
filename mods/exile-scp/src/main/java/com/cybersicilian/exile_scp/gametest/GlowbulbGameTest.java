package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.glowbulb.GlowbulbBushBlock;
import com.cybersicilian.exile_scp.quiet.OverworldBreachFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The glowbulb (#1059) and overworld breach patch (#3359). */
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

    @GameTest(template = "specimen_cell")
    public static void breachScattersRipeGlowbulbsOnNearbySoil(GameTestHelper h) {
        CarbuncleGameTest.clear(h, 12);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 2, z), (x == 1 && z == 1) ? Blocks.STONE : Blocks.DIRT);
            }
        }
        BlockPos breach = new BlockPos(1, 3, 1);
        h.setBlock(breach, ScpRegistry.BREACH.get());
        h.setBlock(breach.above(), ScpRegistry.BREACH.get());
        int placed = OverworldBreachFeature.scatterGlowbulbs(h.getLevel(), h.absolutePos(breach), h.getLevel().getRandom());
        int found = 0;
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                if (x == 1 && z == 1) continue;
                BlockState state = h.getBlockState(new BlockPos(x, 3, z));
                if (state.is(ScpRegistry.GLOWBULB_BUSH.get()) && state.getValue(GlowbulbBushBlock.AGE) == 3) {
                    found++;
                }
            }
        }
        h.assertTrue(placed >= 3 && placed <= 6 && found == placed,
                "Expected 3..6 ripe glowbulbs beside breach, placed=" + placed + " found=" + found);
        h.succeed();
    }
}
