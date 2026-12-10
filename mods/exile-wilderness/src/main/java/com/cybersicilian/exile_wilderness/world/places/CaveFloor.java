package com.cybersicilian.exile_wilderness.world.places;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.MapColor;

/**
 * A held map's ground under a ceiling (the Undergarden, the Nether, the Core; #2766). Vanilla's map draws a ceilinged
 * level as dirt-and-stone noise, so its towns would be lettered over nothing. Here a column's ground is the floor of
 * its highest open space, as the world map reads it ({@code WorldMapSampler}): down through the roof, down through the
 * open space, and the first block that stops you is the floor. A column that is rock from roof to floor has none.
 * Only a loaded chunk is read, section by section, so an all-air section is passed in one step. A pixel asks for its
 * own column and its west and north neighbours', so floors are kept for a second ({@link #KEEP_TICKS}) and each column
 * is read about once a pass. Server thread only.
 */
final class CaveFloor {
    /** A column's floor: its height and its block's map colour; {@link #rock} (no colour) where there is no open space. */
    record Floor(int y, MapColor colour) {
        boolean rock() {
            return colour == MapColor.NONE;
        }
    }

    static final int ROCK_Y = Integer.MIN_VALUE + 1;
    /** How long a column's floor is kept, and the most kept per level before they are all dropped. */
    static final int KEEP_TICKS = 20, KEEP_MAX = 1 << 15;
    private static final Map<ResourceKey<Level>, Kept> KEPT = new HashMap<>();

    private static final class Kept {
        final Long2ObjectOpenHashMap<Floor> floors = new Long2ObjectOpenHashMap<>();
        long since;
    }

    private CaveFloor() {
    }

    /** The floor at (x, z), or null when its chunk is not loaded. */
    static Floor at(ServerLevel level, int x, int z) {
        Kept kept = KEPT.computeIfAbsent(level.dimension(), k -> new Kept());
        long now = level.getGameTime();
        if (now - kept.since >= KEEP_TICKS || now < kept.since || kept.floors.size() >= KEEP_MAX) {
            kept.floors.clear();
            kept.since = now;
        }
        long key = ChunkPos.asLong(x, z);   // a column, packed as a chunk position packs
        Floor f = kept.floors.get(key);
        if (f == null) {
            f = read(level, x, z);
            if (f != null) kept.floors.put(key, f);
        }
        return f;
    }

    private static Floor read(ServerLevel level, int x, int z) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) {
            return null;
        }
        LevelChunkSection[] sections = chunk.getSections();
        int lx = x & 15, lz = z & 15;
        // From the top of the level's logical height (the Nether's roof is at 127 under 128 more of air), never above.
        int top = Math.min(level.getMaxBuildHeight(), level.getMinBuildHeight() + level.dimensionType().logicalHeight()) - 1;
        boolean roofed = false;   // met the roof
        boolean open = false;     // passed the roof into open space
        for (int s = chunk.getSectionIndex(top); s >= 0; s--) {
            LevelChunkSection section = sections[s];
            int base = chunk.getSectionYFromSectionIndex(s) << 4;
            if (section.hasOnlyAir()) {
                open = roofed;
                continue;
            }
            for (int ly = Math.min(15, top - base); ly >= 0; ly--) {
                BlockState state = section.getBlockState(lx, ly, lz);
                boolean stops = !state.isAir() && (state.blocksMotion() || !state.getFluidState().isEmpty());
                if (!stops) {
                    open = roofed;
                } else if (!open) {
                    roofed = true;
                } else {
                    BlockPos at = new BlockPos(x, base + ly, z);
                    return new Floor(base + ly, state.getMapColor(level, at));
                }
            }
        }
        return new Floor(ROCK_Y, MapColor.NONE);
    }

    /** The floor's height at (x, z) for shading, or {@code otherwise} where it is not loaded or is rock. */
    static int height(ServerLevel level, int x, int z, int otherwise) {
        Floor f = at(level, x, z);
        return f == null || f.rock() ? otherwise : f.y();
    }
}
