package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The pollution loop end to end: emitters raise a chunk's air, scrubbers lower it, with steps forced by the test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PollutionGameTest {
    private PollutionGameTest() {}

    @GameTest(template = "empty")
    public static void litFurnaceRaisesAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        PollutionService svc = PollutionService.INSTANCE;
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        double before = svc.airAt(level, at);
        for (int i = 0; i < 3; i++) svc.step(level);
        double after = svc.airAt(level, at);
        String why = " tracked " + svc.tracked(level) + " emission " + svc.emission(level) + " row " + PollutionTable.INSTANCE.rowFor(level.getBlockState(at))
                + " be " + level.getBlockEntity(at) + " state " + level.getBlockState(at) + " key " + net.minecraft.world.level.ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4)
                + " chunkTracked " + svc.isTracked(level, at);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR.defaultBlockState());
        if (after <= before) {
            helper.fail("A lit furnace did not raise the air: " + before + " -> " + after + why);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void coldFurnaceDoesNotPollute(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.FURNACE.defaultBlockState());
        double emitted = PollutionService.INSTANCE.emission(level).getOrDefault(net.minecraft.world.level.ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4), 0.0);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR.defaultBlockState());
        if (emitted > 0) {
            helper.fail("An unlit furnace emitted " + emitted);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void scrubberLowersAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        PollutionService svc = PollutionService.INSTANCE;
        svc.addAir(level, at, 200);
        helper.setBlock(new BlockPos(1, 1, 1), PollutionRegistry.SCRUBBER.get().defaultBlockState());
        double before = svc.airAt(level, at);
        for (int i = 0; i < 3; i++) svc.step(level);
        double after = svc.airAt(level, at);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR.defaultBlockState());
        svc.addAir(level, at, -1e9);
        if (!(after < before)) {
            helper.fail("A scrubber did not lower the air: " + before + " -> " + after);
            return;
        }
        helper.succeed();
    }
}
