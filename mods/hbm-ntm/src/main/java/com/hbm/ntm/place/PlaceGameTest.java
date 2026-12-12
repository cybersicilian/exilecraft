package com.hbm.ntm.place;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.ContaminationSink;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Slice 7 (#2529): crouched cuts defuse the crashed bomb, one standing cut sets it off with a spill; trinitite keeps its
 * chunk contaminated.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class PlaceGameTest {
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private PlaceGameTest() {}

    @GameTest(template = "empty")
    public static void theCrashedBombIsDefusedOrSetOff(GameTestHelper h) {
        double[] spilled = {0};
        ContaminationSink before = ContaminationSink.get();
        ContaminationSink.install(new ContaminationSink() {
            @Override
            public void contaminate(ServerLevel level, BlockPos pos, Kind kind, double amount) { spilled[0] += amount; }

            @Override
            public double levelAt(ServerLevel level, BlockPos pos) { return spilled[0]; }
        });
        try {
            ServerLevel level = h.getLevel();
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            player.setShiftKeyDown(true);
            h.setBlock(AT, PlaceRegistry.CRASHED_BOMB.get());
            BlockPos pos = h.absolutePos(AT);
            for (int i = 0; i < CrashedBomb.WIRES; i++) CrashedBomb.cut(level, pos, level.getBlockState(pos), player);
            h.assertBlockPresent(Blocks.AIR, AT);
            h.assertTrue(spilled[0] == 0, "a careful hand defuses it without a spill");
            h.setBlock(AT, PlaceRegistry.CRASHED_BOMB.get());
            player.setShiftKeyDown(false);
            CrashedBomb.cut(level, pos, level.getBlockState(pos), player);
            h.assertTrue(spilled[0] == CrashedBomb.SPILL, "a standing cut sets it off");
            spilled[0] = 0;
            h.setBlock(AT, PlaceRegistry.TRINITITE.get());
            level.getBlockState(pos).randomTick(level, pos, level.random);
            h.assertTrue(spilled[0] == Trinitite.FLOOR, "trinitite keeps its chunk hot");
            level.getBlockState(pos).randomTick(level, pos, level.random);
            h.assertTrue(spilled[0] == Trinitite.FLOOR, "and no hotter");
        } finally {
            ContaminationSink.install(before);
        }
        h.succeed();
    }
}
