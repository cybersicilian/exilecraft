package com.cybersicilian.exile_frontier.boss.kaplan;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * The keep's own fire, which goes out when Kaplan falls and is lit again when he comes back (docs/bosses/
 * 23-kaplan.md, The memorable moment and Drops, "He comes back"; #1942, not compiled): the four lavafalls from the
 * Pit Hall's wall niches, the six fire cages, the Bailey's four clamps and the smoking clamps on the two colossi's
 * backs. The positions are the keep's ({@code KeepPlan}, {@code KeepHall}, {@code KeepWards}, {@code KeepColossus} in
 * Exile Wilderness, copied as {@link KaplanArena}'s are). Each is touched only if the keep's block is there, so a
 * Kaplan fought anywhere else changes nothing.
 */
final class KeepFires {
    /** The lavafalls' niches (KeepPlan.HALL_WALL_IN, LAVAFALL_Y, LAVAFALL_Z): a source between two magma blocks. */
    private static final int FALL_X = 25, FALL_Y = 46;
    private static final int[] FALL_Z = {-26, -50};
    /** The colossi (KeepPlan.COLOSSUS_X, COLOSSUS_Z) and the campfires on their clamps (KeepColossus). */
    private static final int COLOSSUS_X = 19, COLOSSUS_Z = 61;
    private static final int[][] COLOSSUS_FIRES = {{-3, 32, -5}, {3, 32, -5}, {0, 33, -4}};

    private KeepFires() {
    }

    /** He has fallen: the lavafalls stop, the cages gutter out, and the clamps stop smoking. */
    static void douse(ServerLevel level, KaplanArena arena) {
        set(level, arena, false);
    }

    /** He is back: the lavafalls run, the cages burn and the clamps smoke again. */
    static void relight(ServerLevel level, KaplanArena arena) {
        set(level, arena, true);
    }

    private static void set(ServerLevel level, KaplanArena arena, boolean lit) {
        BlockPos o = arena.origin();
        for (int side : new int[] {-1, 1}) {
            for (int z : FALL_Z) {
                BlockPos niche = o.offset(side * FALL_X, FALL_Y, z);
                if (!level.isLoaded(niche) || !level.getBlockState(niche.above()).is(Blocks.MAGMA_BLOCK)) continue;
                boolean runs = level.getFluidState(niche).isSource();
                if (lit && !runs && level.getBlockState(niche).isAir()) {
                    level.setBlock(niche, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
                    level.scheduleTick(niche, Fluids.LAVA, 0);
                } else if (!lit && runs) {
                    level.setBlock(niche, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); // the fall drains by itself
                }
            }
            for (int[] f : COLOSSUS_FIRES) campfire(level, o.offset(side * COLOSSUS_X + f[0], f[1], COLOSSUS_Z + f[2]), lit);
        }
        for (int i = 0; i < KaplanArena.CAGES; i++) {
            BlockPos brazier = arena.cage(i);
            if (!level.isLoaded(brazier) || !level.getBlockState(brazier).is(Blocks.NETHERRACK)) continue;
            BlockState over = level.getBlockState(brazier.above());
            if (lit && over.isAir()) {
                level.setBlock(brazier.above(), Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
            } else if (!lit && over.is(Blocks.FIRE)) {
                level.setBlock(brazier.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (int i = 0; i < KaplanArena.CLAMPS.length; i++) campfire(level, arena.clamp(i), lit);
    }

    private static void campfire(ServerLevel level, BlockPos at, boolean lit) {
        if (!level.isLoaded(at)) return;
        BlockState fire = level.getBlockState(at);
        if (fire.hasProperty(CampfireBlock.LIT) && fire.getValue(CampfireBlock.LIT) != lit) {
            level.setBlock(at, fire.setValue(CampfireBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }
}
