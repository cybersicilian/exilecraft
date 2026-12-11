package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * The nearest chunk where a random-spread structure may start, found cheaply (#499): walk the spread's grid outward
 * from a chunk and test each candidate's placement rules, its biome at sea level and (for our landmark kinds) its
 * radius band. Vanilla's findNearestMapStructure also tries each start, which generates terrain and blocked a fresh
 * Tectonic world for a minute or more; this reads only noise. A start can still fail on the ground (too steep or wet).
 *
 * <p>A set thinned on the ball ({@code exile_wilderness:globe_spread}, #1617) keeps or drops each candidate in
 * {@code isStructureChunk}, so the walk skips the dropped ones like any other refusal. "Nearest" stays the map
 * distance: it answers how far to walk, and a walker crosses map blocks.
 */
public final class SpreadFinder {
    private SpreadFinder() {
    }

    /** The first candidate on the nearest grid ring that passes, or null within maxRings rings. */
    public static ChunkPos nearest(ServerLevel level, RandomSpreadStructurePlacement spread, Holder<Structure> structure,
                                   ChunkPos from, int maxRings) {
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        long seed = state.getLevelSeed();
        int spacing = spread.spacing();
        ChunkPos best = null;
        long bestD = Long.MAX_VALUE;
        for (int r = 0; r <= maxRings && best == null; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue; // only this ring's cells
                    }
                    ChunkPos c = spread.getPotentialStructureChunk(seed, from.x + dx * spacing, from.z + dz * spacing);
                    long d = (long) (c.x - from.x) * (c.x - from.x) + (long) (c.z - from.z) * (c.z - from.z);
                    if (d < bestD && fits(level, state, spread, structure.value(), c)) {
                        best = c;
                        bestD = d;
                    }
                }
            }
        }
        return best;
    }

    /**
     * The candidate chunk of the spread's grid cell ({@code cellX, cellZ}, in spacings) if it passes the same tests as
     * {@link #nearest}, else null (the atlas's star chart charts craters by it, #1790).
     */
    public static ChunkPos inCell(ServerLevel level, RandomSpreadStructurePlacement spread, Holder<Structure> structure,
                                  int cellX, int cellZ) {
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        ChunkPos c = spread.getPotentialStructureChunk(state.getLevelSeed(), cellX * spread.spacing(), cellZ * spread.spacing());
        return fits(level, state, spread, structure.value(), c) ? c : null;
    }

    private static boolean fits(ServerLevel level, ChunkGeneratorStructureState state, RandomSpreadStructurePlacement spread,
                                Structure structure, ChunkPos c) {
        if (structure instanceof LandmarkStructure ls) {
            double r = Math.hypot(c.getMiddleBlockX(), c.getMiddleBlockZ());
            if (r < ls.minRadius || r > ls.maxRadius) {
                return false;
            }
        }
        if (!spread.isStructureChunk(state, c.x, c.z)) {
            return false;
        }
        var biome = state.biomeSource.getNoiseBiome(QuartPos.fromBlock(c.getMiddleBlockX()), QuartPos.fromBlock(level.getSeaLevel()),
                QuartPos.fromBlock(c.getMiddleBlockZ()), state.randomState().sampler());
        return structure.biomes().contains(biome);
    }
}
