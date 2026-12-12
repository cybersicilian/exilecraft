package com.hbm.ntm.nuke;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.StrikeGuard;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * The crater benchmark (docs/plans/hbm-port.md § 2.2 "Performance limits"; #3401): a full implosion crater (radius 48)
 * in a stone half-sphere of ground, force-loaded. Done when the server holds 18 TPS or better throughout (a smoothed
 * tick of 55 ms or less), the crater finishes inside 60 s, and the heap grows less than 256 MB past its start. Runs in
 * a batch of its own, as the crater overruns any neighbour; not required, so a slow machine reports rather than fails
 * the build.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class CraterBenchmarkGameTest {
    static final int R = NukeKind.IMPLOSION.radius;
    static final float WORST_TICK_MS = 1000f / 18;
    static final int WITHIN_TICKS = 60 * 20;
    static final long HEAP_GROWTH = 256L << 20;

    private CraterBenchmarkGameTest() {}

    @GameTest(template = "empty", timeoutTicks = WITHIN_TICKS + 200, batch = "hbm_crater_benchmark", required = false)
    public static void anImplosionCraterHoldsTheTickBudget(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos centre = h.absolutePos(new BlockPos(1, 1, 1)).above(R);
        int reach = (int) Math.ceil(R * 1.5) + 16;
        for (int cx = (centre.getX() - reach) >> 4; cx <= (centre.getX() + reach) >> 4; cx++) {
            for (int cz = (centre.getZ() - reach) >> 4; cz <= (centre.getZ() + reach) >> 4; cz++) level.setChunkForced(cx, cz, true);
        }
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -R - 8; x <= R + 8; x++) for (int z = -R - 8; z <= R + 8; z++) for (int y = -R; y <= 0; y++) {
            p.set(centre.getX() + x, centre.getY() + y, centre.getZ() + z);
            level.setBlock(p, stone, Block.UPDATE_CLIENTS);
        }
        StrikeGuard.install(new StrikeGuard() {
            @Override public boolean shields(ServerLevel l, BlockPos pos, @Nullable UUID owner) { return false; }
            @Override public double falloutShare(ServerLevel l, BlockPos pos, @Nullable UUID owner) { return 1; }
            @Override public boolean forbids(ServerLevel l, BlockPos c) { return false; }
            @Override public void struck(ServerLevel l, BlockPos c, @Nullable UUID owner, String device) {}
        });
        Runtime rt = Runtime.getRuntime();
        System.gc();
        long heap0 = rt.totalMemory() - rt.freeMemory();
        long start = level.getGameTime();
        float[] worst = {0};
        long[] heapMax = {heap0};
        h.assertTrue(Craters.detonate(level, centre, NukeKind.IMPLOSION, null, 0), "the crater was refused");
        h.onEachTick(() -> {
            worst[0] = Math.max(worst[0], level.getServer().getCurrentSmoothedTickTime());
            heapMax[0] = Math.max(heapMax[0], rt.totalMemory() - rt.freeMemory());
        });
        h.succeedWhen(() -> {
            h.assertFalse(Craters.busy(level), "the crater is still working");
            StrikeGuard.install(null);
            long took = level.getGameTime() - start;
            h.assertTrue(took <= WITHIN_TICKS, "the crater took " + took + " ticks, past 60 s");
            h.assertTrue(worst[0] <= WORST_TICK_MS, "a smoothed tick reached " + worst[0] + " ms, under 18 TPS");
            h.assertTrue(heapMax[0] - heap0 < HEAP_GROWTH, "the heap grew " + ((heapMax[0] - heap0) >> 20) + " MB");
            h.assertBlockPresent(Blocks.AIR, new BlockPos(1, 1, 1).above(R).below(R / 2));
            for (int cx = (centre.getX() - reach) >> 4; cx <= (centre.getX() + reach) >> 4; cx++) {
                for (int cz = (centre.getZ() - reach) >> 4; cz <= (centre.getZ() + reach) >> 4; cz++) level.setChunkForced(cx, cz, false);
            }
        });
    }
}
