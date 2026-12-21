package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_core.alchemy.ReagentBrews;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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

    @GameTest(template = "empty", batch = "sour_throat")
    public static void aThroatJoinsOnlyReachableCaves(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos mouth = h.absolutePos(new BlockPos(2, 8, 2));
        int x = mouth.getX(), y = mouth.getY(), z = mouth.getZ();
        BoundingBox box = new BoundingBox(x, y - 6, z, x, y, z);
        BlockState[] original = new BlockState[7];
        for (int i = 0; i <= 6; i++) original[i] = level.getBlockState(mouth.below(i));
        SourThroat.Lining stone = (a, b, c, down) -> Blocks.STONE.defaultBlockState();
        SourThroat.Own outside = (a, b, c) -> false;
        try {
            for (int i = 0; i <= 6; i++) {
                level.setBlock(mouth.below(i), (i == 0 || i >= 4 ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 2);
            }
            h.assertFalse(SourThroat.open(level, box, x, y, z, -2, 6, 17L, (a, b, c) -> true, stone),
                    "a rift cannot count itself as a cave");
            for (var barrier : java.util.List.of(Blocks.BEDROCK, Blocks.PACKED_MUD, Blocks.WATER)) {
                level.setBlock(mouth.below(2), barrier.defaultBlockState(), 2);
                h.assertFalse(SourThroat.open(level, box, x, y, z, -2, 6, 17L, outside, stone), "protected barrier");
                h.assertTrue(level.getBlockState(mouth.below(2)).is(barrier)
                        && level.getBlockState(mouth.below()).is(Blocks.STONE)
                        && level.getBlockState(mouth.below(3)).is(Blocks.STONE), "no partial bore");
            }
            level.setBlock(mouth.below(2), Blocks.STONE.defaultBlockState(), 2);
            h.assertTrue(SourThroat.open(level, box, x, y, z, -2, 6, 17L, outside, stone), "joined a dry cave");
            for (int i = 0; i <= 6; i++) h.assertTrue(level.getBlockState(mouth.below(i)).isAir(), "open at " + i);
        } finally {
            for (int i = 0; i <= 6; i++) level.setBlock(mouth.below(i), original[i], 2);
        }
        h.succeed();
    }
}
