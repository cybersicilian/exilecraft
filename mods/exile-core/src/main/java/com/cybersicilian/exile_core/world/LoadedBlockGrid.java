package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.FurnitureSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * A level's grid that never loads a chunk: what isn't loaded is open, so a room reaching into it isn't enclosed. For
 * scans asked every second for every player (the building you stand in, the room card).
 */
public record LoadedBlockGrid(ServerLevel level, LevelBlockGrid grid) implements BlockGrid {
    public LoadedBlockGrid(ServerLevel level) { this(level, new LevelBlockGrid(level)); }

    /** A pending ticket is not a ready chunk. Never wait for generation in a server tick. */
    public static boolean ready(Level level, int x, int z) {
        if (level instanceof ServerLevel server) {
            return server.getServer().isSameThread() && server.getChunkSource().getChunkNow(x >> 4, z >> 4) != null;
        }
        return level.hasChunk(x >> 4, z >> 4);
    }

    public static boolean ready(Level level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && ready(level, pos.getX(), pos.getZ());
    }

    public static boolean readyAround(Level level, BlockPos center, int radius) {
        for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
            for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                if (!ready(level, x << 4, z << 4)) return false;
            }
        }
        return radius >= 0;
    }

    private boolean loaded(int x, int z) { return ready(level, x, z); }

    @Override
    public Kind kind(int x, int y, int z) { return loaded(x, z) ? grid.kind(x, y, z) : Kind.OPEN; }

    @Override
    public Iterable<com.cybersicilian.exile.rules.RoomScan.Placed> adornments() {
        return grid.adornments();
    }

    @Override
    public FurnitureSpec furniture(int x, int y, int z) { return loaded(x, z) ? grid.furniture(x, y, z) : null; }

    @Override
    public boolean unworked(int x, int y, int z) { return loaded(x, z) && grid.unworked(x, y, z); }

    @Override
    public Step step(int x, int y, int z) { return loaded(x, z) ? grid.step(x, y, z) : Step.NONE; }
}
