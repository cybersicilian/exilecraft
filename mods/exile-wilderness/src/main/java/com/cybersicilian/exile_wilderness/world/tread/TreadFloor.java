package com.cybersicilian.exile_wilderness.world.tread;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Reads only loaded real blocks. Unknown structure references or chunks are pending, never clear. */
public final class TreadFloor implements FloorRoute.Probe {
    private final ServerLevel level;
    private final int minX, maxX, minZ, maxZ;

    public TreadFloor(ServerLevel level, int minX, int maxX, int minZ, int maxZ) {
        this.level = level;
        this.minX = minX; this.maxX = maxX; this.minZ = minZ; this.maxZ = maxZ;
    }

    @Override public FloorRoute.Cell check(FloorRoute.Point from, FloorRoute.Point to) {
        if (to.x() < minX || to.x() > maxX || to.z() < minZ || to.z() > maxZ
                || to.y() <= level.getMinBuildHeight() || to.y() + 2 >= level.getMaxBuildHeight()) {
            return FloorRoute.Cell.BLOCKED;
        }
        BlockPos foot = new BlockPos(to.x(), to.y(), to.z());
        if (!level.hasChunk(from.x() >> 4, from.z() >> 4)
                || !level.hasChunk(foot.getX() >> 4, foot.getZ() >> 4)) return FloorRoute.Cell.PENDING;
        FloorRoute.Cell structure = structureAt(foot);
        if (structure != FloorRoute.Cell.OPEN) return structure;
        if (!level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), Direction.UP))
            return FloorRoute.Cell.BLOCKED;
        if (!waterClear(foot) || !waterClear(foot.above())) return FloorRoute.Cell.BLOCKED;
        if (to.y() > from.y()) {
            BlockPos aboveStart = new BlockPos(from.x(), from.y() + 2, from.z());
            if (!level.hasChunk(aboveStart.getX() >> 4, aboveStart.getZ() >> 4)) return FloorRoute.Cell.PENDING;
            if (!waterClear(aboveStart)) return FloorRoute.Cell.BLOCKED;
        }
        return FloorRoute.Cell.OPEN;
    }

    private boolean waterClear(BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private FloorRoute.Cell structureAt(BlockPos pos) {
        ChunkAccess chunk = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.STRUCTURE_REFERENCES, false);
        if (chunk == null) return FloorRoute.Cell.PENDING;
        BoundingBox box = new BoundingBox(pos.getX(), pos.getY() - 1, pos.getZ(),
                pos.getX(), pos.getY() + 2, pos.getZ());
        for (Map.Entry<Structure, LongSet> refs : chunk.getAllReferences().entrySet()) {
            for (long ref : refs.getValue()) {
                ChunkPos home = new ChunkPos(ref);
                if (!level.hasChunk(home.x, home.z)) return FloorRoute.Cell.PENDING;
                ChunkAccess origin = level.getChunk(home.x, home.z, ChunkStatus.STRUCTURE_STARTS, false);
                if (origin == null) return FloorRoute.Cell.PENDING;
                StructureStart start = origin.getStartForStructure(refs.getKey());
                if (start == null || !start.isValid() || !start.getBoundingBox().intersects(box)) continue;
                for (StructurePiece piece : start.getPieces()) {
                    if (piece.getBoundingBox().intersects(box)) return FloorRoute.Cell.BLOCKED;
                }
            }
        }
        return FloorRoute.Cell.OPEN;
    }
}
