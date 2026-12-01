package com.cybersicilian.exile_wilderness.world.rings;

import java.util.EnumSet;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Empties the columns of a freshly noise-filled chunk that lie past the disc's edge (VoidEdgeNoiseMixin), then
 * re-reads its worldgen heightmaps so the surface, carvers, features and first mobs see open sky there.
 */
public final class VoidCut {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private VoidCut() {
    }

    public static ChunkAccess empty(ChunkAccess chunk, RingBiomeSource rings) {
        int x0 = chunk.getPos().getMinBlockX();
        int z0 = chunk.getPos().getMinBlockZ();
        LevelChunkSection[] sections = chunk.getSections();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                if (!rings.isVoidColumn(x0 + lx, z0 + lz)) {
                    continue;
                }
                for (LevelChunkSection section : sections) {
                    if (section.hasOnlyAir()) {
                        continue;
                    }
                    for (int ly = 0; ly < 16; ly++) {
                        section.setBlockState(lx, ly, lz, AIR, false);
                    }
                }
            }
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
        return chunk;
    }
}
