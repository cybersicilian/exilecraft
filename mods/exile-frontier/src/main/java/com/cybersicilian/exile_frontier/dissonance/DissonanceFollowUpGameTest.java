package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_core.alchemy.ReagentBrews;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dissonance follow-ups (#3296): Act 8 Seal speed-up, salt wash tuning sour ground back, and Shardglass clusters. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DissonanceFollowUpGameTest {
    private DissonanceFollowUpGameTest() {}

    @GameTest(template = "empty")
    public static void saltWashTunesSourGroundAndClusterExists(GameTestHelper h) {
        BlockPos turf = new BlockPos(1, 2, 1), stone = new BlockPos(2, 2, 1);
        h.setBlock(turf, SourGround.SOUR_TURF.get());
        h.setBlock(stone, SourGround.SOUR_STONE.get());
        h.setBlock(new BlockPos(2, 3, 1), SourGround.SHARDGLASS_CLUSTER.get());
        boolean washed = ReagentBrews.saltWash(h.getLevel(), h.absolutePos(turf), 3);
        h.assertTrue(washed, "salt wash should tune sour ground within 3 blocks");
        h.assertTrue(h.getBlockState(turf).is(Blocks.GRASS_BLOCK), "sour turf should tune back to grass");
        h.assertTrue(h.getBlockState(stone).is(Blocks.STONE), "sour stone should tune back to stone");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void spreadSpeedsUpOnceTheSealBreaks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int base = level.getGameRules().getInt(SourGround.SPREAD);
        boolean wasBroken = SourSpread.sealBroken(level);
        int expectedBefore = base <= 0 ? 0 : wasBroken
                ? (int) Math.min(100L, (long) base * SourSpread.SEAL_MULT) : Math.min(100, base);
        h.assertTrue(SourSpread.effectiveChance(level) == expectedBefore, "unexpected base spread chance");
        if (!wasBroken) {
            FoundryData.get(level.getServer()).setFlag(SourSpread.SEAL_FLAG);
            try {
                h.assertTrue(SourSpread.effectiveChance(level) == (int) Math.min(100L, (long) base * SourSpread.SEAL_MULT),
                        "spread should multiply by SEAL_MULT after the Seal breaks");
            } finally {
                FoundryData.get(level.getServer()).clearFlag(SourSpread.SEAL_FLAG);
            }
        }
        h.succeed();
    }
}
