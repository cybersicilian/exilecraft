package com.cybersicilian.exile_wilderness.world.site;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Whether a structure's piece covers a box, for features that run after the structures and must not build into them
 * (#3446: a loess pillar of silt stood in the Wayworks market's square). It reads the structure references of the
 * chunks the box spans and their starts, as vanilla's structure pass does during the same feature step, so it needs
 * no structure manager. A piece's box counts as it reports it, a site's graded apron included.
 *
 * <p>During generation only the chunks within one of the one being decorated hold their references: farther ones are
 * at the structure-starts stage, and asking a {@link WorldGenRegion} for more throws whatever {@code requireChunk}
 * says. So references are read from those 3x3 chunks only, which are all a feature may write anyway.
 */
public final class StructureCover {
    private StructureCover() {
    }

    /** Whether any structure piece's box meets {@code box}. */
    public static boolean covers(WorldGenLevel level, BoundingBox box) {
        int x0 = box.minX() >> 4, x1 = box.maxX() >> 4, z0 = box.minZ() >> 4, z1 = box.maxZ() >> 4;
        if (level instanceof WorldGenRegion region) {
            ChunkPos c = region.getCenter();
            x0 = Math.max(x0, c.x - 1);
            x1 = Math.min(x1, c.x + 1);
            z0 = Math.max(z0, c.z - 1);
            z1 = Math.min(z1, c.z + 1);
        }
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.STRUCTURE_REFERENCES, false);
                if (chunk == null) {
                    continue;
                }
                for (Map.Entry<Structure, LongSet> refs : chunk.getAllReferences().entrySet()) {
                    if (startsMeet(level, refs.getKey(), refs.getValue(), box)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean startsMeet(WorldGenLevel level, Structure structure, LongSet refs, BoundingBox box) {
        for (long ref : refs) {
            ChunkPos at = new ChunkPos(ref);
            if (!level.hasChunk(at.x, at.z)) {
                continue;
            }
            ChunkAccess home = level.getChunk(at.x, at.z, ChunkStatus.STRUCTURE_STARTS, false);
            StructureStart start = home == null ? null : home.getStartForStructure(structure);
            if (start == null || !start.isValid() || !start.getBoundingBox().intersects(box)) {
                continue;
            }
            for (StructurePiece piece : start.getPieces()) {
                if (piece.getBoundingBox().intersects(box)) {
                    return true;
                }
            }
        }
        return false;
    }
}
