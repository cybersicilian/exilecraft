package com.cybersicilian.exile_core.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * For a GameTest that waits on a block entity's own tick (a crucible melting, a sculk sensor taking a vibration, a
 * mould cooling). The level ticks a block entity only inside the world border ({@code LevelChunk.isTicking}), and
 * the GameTest server lays its grid out at a random origin millions of blocks out, past the border Exile Wilderness
 * sets round the land. On a dev runtime that carries Wilderness (Tinkers', Legends', Command's, Frontier's) no block
 * entity in a test ever ticks by itself: entities, scheduled ticks and random ticks go on, so most tests never notice
 * (first seen 2026-12-15, Frontier's Mossback plinth; then Tinkers' crucible with a melt share of 0 over a lit fire
 * and its deaf sculk sensor).
 *
 * <p>{@link #keep} ticks the block entity at a position once a game tick, with the block's own server ticker, for as
 * long as the test runs and only while that position lies outside the border. Inside the border (a runtime without
 * Wilderness, or a grid that happens to fall on the land) it does nothing, so nothing ticks twice.
 */
public final class BorderTicks {
    private BorderTicks() {}

    /** Keeps whatever block entity stands at {@code relative} ticking while the border leaves it out. */
    public static void keep(GameTestHelper helper, BlockPos relative) {
        keepAt(helper, helper.absolutePos(relative));
    }

    /** As {@link #keep(GameTestHelper, BlockPos)}, for a position in the level's own coordinates. */
    public static void keepAt(GameTestHelper helper, BlockPos absolute) {
        ServerLevel level = helper.getLevel();
        BlockPos at = absolute.immutable();
        helper.onEachTick(() -> {
            if (level.getWorldBorder().isWithinBounds(at) || !level.isLoaded(at)) return;
            BlockEntity be = level.getBlockEntity(at);
            if (be != null && !be.isRemoved()) tick(level, at, be);
        });
    }

    /** Each of {@code relatives}, as {@link #keep(GameTestHelper, BlockPos)}. */
    public static void keep(GameTestHelper helper, BlockPos... relatives) {
        for (BlockPos relative : relatives) keep(helper, relative);
    }

    /** Whether the level leaves the block entity at {@code relative} unticked, for failure messages. */
    public static boolean leftOut(GameTestHelper helper, BlockPos relative) {
        return leftOutAt(helper, helper.absolutePos(relative));
    }

    /** As {@link #leftOut}, for a position in the level's own coordinates. */
    public static boolean leftOutAt(GameTestHelper helper, BlockPos absolute) {
        return !helper.getLevel().getWorldBorder().isWithinBounds(absolute);
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> void tick(ServerLevel level, BlockPos at, T be) {
        BlockState state = level.getBlockState(at);
        if (!be.getType().isValid(state)) return;
        BlockEntityTicker<T> ticker = state.getTicker(level, (BlockEntityType<T>) be.getType());
        if (ticker != null) ticker.tick(level, at, state, be);
    }
}
