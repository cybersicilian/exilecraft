package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.FurnitureSpec;
import net.minecraft.server.level.ServerLevel;

/**
 * A level's grid that never loads a chunk: what isn't loaded is open, so a room reaching into it isn't enclosed. For
 * scans asked every second for every player (the building you stand in, the room card).
 */
public record LoadedBlockGrid(ServerLevel level, LevelBlockGrid grid) implements BlockGrid {
    public LoadedBlockGrid(ServerLevel level) { this(level, new LevelBlockGrid(level)); }

    private boolean loaded(int x, int z) { return level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null; }

    @Override
    public Kind kind(int x, int y, int z) { return loaded(x, z) ? grid.kind(x, y, z) : Kind.OPEN; }

    @Override
    public FurnitureSpec furniture(int x, int y, int z) { return loaded(x, z) ? grid.furniture(x, y, z) : null; }

    @Override
    public boolean unworked(int x, int y, int z) { return loaded(x, z) && grid.unworked(x, y, z); }

    @Override
    public Step step(int x, int y, int z) { return loaded(x, z) ? grid.step(x, y, z) : Step.NONE; }
}
