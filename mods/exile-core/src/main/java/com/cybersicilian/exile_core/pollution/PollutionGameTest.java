package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.LandAbsorption;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The pollution loop end to end: emitters raise a chunk's air, scrubbers lower it, with steps forced by the test. The
 * campfire stands in for every emitter (the vanilla furnaces are cut; tools/pollution/emitters.csv, #2490 M19).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PollutionGameTest {
    private PollutionGameTest() {}

    @GameTest(template = "empty")
    public static void litCampfireRaisesAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        PollutionService svc = PollutionService.INSTANCE;
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        double before = svc.airAt(level, at);
        for (int i = 0; i < 3; i++) svc.step(level);
        double after = svc.airAt(level, at);
        String why = " tracked " + svc.tracked(level) + " emission " + svc.emission(level) + " row " + PollutionTable.INSTANCE.rowFor(level.getBlockState(at))
                + " be " + level.getBlockEntity(at) + " state " + level.getBlockState(at) + " key " + net.minecraft.world.level.ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4)
                + " chunkTracked " + svc.isTracked(level, at);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR.defaultBlockState());
        if (after <= before) {
            helper.fail("A lit campfire did not raise the air: " + before + " -> " + after + why);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void coldCampfireDoesNotPollute(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        double emitted = PollutionService.INSTANCE.emission(level).getOrDefault(net.minecraft.world.level.ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4), 0.0);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR.defaultBlockState());
        if (emitted > 0) {
            helper.fail("An unlit campfire emitted " + emitted);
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

    /**
     * Land absorption (#1115): the test's chunk, topped with leaves at every sampled column, clears the same air
     * faster than when topped with stone. The level's air map is saved before and put back after, so neighbouring
     * tests and the two runs don't see each other's air.
     */
    @GameTest(template = "empty")
    public static void forestClearsFasterThanStone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        double forest = clearAfter(level, at, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        data.set(saved);
        double stone = clearAfter(level, at, Blocks.STONE.defaultBlockState());
        data.set(saved);
        if (!(forest + 1 < stone)) {
            helper.fail("A forested chunk did not clear faster than stone: forest " + forest + ", stone " + stone);
            return;
        }
        helper.succeed();
    }

    /** Tops the chunk's sampled columns with {@code surface}, puts 200 air in it, steps ten times, clears up; the air left. */
    private static double clearAfter(ServerLevel level, BlockPos at, BlockState surface) {
        ChunkPos cp = new ChunkPos(at);
        List<BlockPos> placed = new ArrayList<>();
        for (int ox : LandAbsorption.offsets(LandAbsorption.PER_SIDE)) {
            for (int oz : LandAbsorption.offsets(LandAbsorption.PER_SIDE)) {
                int x = cp.getBlockX(ox), z = cp.getBlockZ(oz);
                BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
                level.setBlock(top, surface, 2);
                placed.add(top);
            }
        }
        PollutionService svc = PollutionService.INSTANCE;
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> air = new HashMap<>(data.air());
        air.keySet().removeIf(k -> Math.abs(ChunkPos.getX(k) - cp.x) <= 12 && Math.abs(ChunkPos.getZ(k) - cp.z) <= 12);
        data.set(air);
        svc.addAir(level, at, 200);
        for (int i = 0; i < 10; i++) svc.step(level);
        double left = svc.airAt(level, at);
        for (BlockPos p : placed) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        return left;
    }
}
