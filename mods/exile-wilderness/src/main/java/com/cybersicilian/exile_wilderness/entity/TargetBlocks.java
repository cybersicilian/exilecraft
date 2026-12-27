package com.cybersicilian.exile_wilderness.entity;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Negative test for a short-range block search. A possible hit still needs the caller's exact scan. */
public final class TargetBlocks {
    private TargetBlocks() {}

    /** Inclusive, ordered corners. The predicate must depend only on the block state. */
    public static boolean mayContain(LevelReader level, BlockPos min, BlockPos max, Predicate<BlockState> match) {
        if (!(level instanceof ServerLevel server) || min.getY() < level.getMinBuildHeight()
                || max.getY() >= level.getMaxBuildHeight()) return true;

        int first = level.getSectionIndex(min.getY()), last = level.getSectionIndex(max.getY());
        for (int x = min.getX() >> 4; x <= (max.getX() >> 4); x++) {
            for (int z = min.getZ() >> 4; z <= (max.getZ() >> 4); z++) {
                // Never load a chunk for the precheck. Keep the caller's missing-chunk policy.
                LevelChunk chunk = server.getChunkSource().getChunkNow(x, z);
                if (chunk == null) return true;
                for (int i = first; i <= last; i++) {
                    if (chunk.getSection(i).maybeHas(match)) return true;
                }
            }
        }
        return false;
    }
}

