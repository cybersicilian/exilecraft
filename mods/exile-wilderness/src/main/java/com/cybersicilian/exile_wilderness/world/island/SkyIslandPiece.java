package com.cybersicilian.exile_wilderness.world.island;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.material.Fluids;

/**
 * A floating island's one piece. Every chunk it touches draws its own columns of the island from the saved plan: the
 * top block, three of filler, the body under them down to the underside; a lake's water, bed and the channel to its
 * spill; the islets; the aerie. The biome's own decoration runs afterwards, so the island's plants, trees and ores
 * are those of the biome it floats in (the overworld's, or the Welkin's sky isle).
 */
public final class SkyIslandPiece extends StructurePiece {
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** Filler blocks under the top before the body starts. */
    private static final int FILLER = 3;

    final IslandPlan plan;

    SkyIslandPiece(IslandPlan plan) {
        super(SkyIslands.PIECE.get(), 0, plan.box());
        this.plan = plan;
    }

    public SkyIslandPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(SkyIslands.PIECE.get(), tag);
        this.plan = IslandPlan.load(tag.getCompound("plan"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.put("plan", plan.save());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        IslandShape shape = plan.shape();
        body(level, chunkBox, shape, plan.origin(), plan.lake());
        for (IslandPlan.Islet islet : plan.islets()) {
            body(level, chunkBox, plan.isletShape(islet), plan.origin().offset(islet.dx(), islet.dy(), islet.dz()), null);
        }
        if (plan.lake() != null && plan.lake().spill() >= 0) {
            spill(level, chunkBox, shape, plan.lake());
        }
        if (plan.hut() != null) {
            Aerie.build(level, generator, chunkBox, plan, RandomSource.create(plan.seed() ^ 0xAE21EL));
        }
    }

    /** One island's (or islet's) columns that fall in this chunk. */
    private void body(WorldGenLevel level, BoundingBox box, IslandShape shape, BlockPos c, IslandShape.Lake lake) {
        IslandSpec.Palette p = plan.palette();
        int e = shape.extent();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), c.getX() - e); x <= Math.min(box.maxX(), c.getX() + e); x++) {
            for (int z = Math.max(box.minZ(), c.getZ() - e); z <= Math.min(box.maxZ(), c.getZ() + e); z++) {
                int dx = x - c.getX();
                int dz = z - c.getZ();
                if (!shape.inside(dx, dz)) {
                    continue;
                }
                int water = lake == null ? 0 : lake.depthAt(shape, dx, dz);
                int top = water > 0 ? 0 : shape.top(dx, dz);
                int below = Math.max(shape.bottom(dx, dz), water + 2);
                for (int dy = -below; dy <= top; dy++) {
                    int y = c.getY() + dy;
                    if (y < box.minY() || y > box.maxY()) {
                        continue;
                    }
                    BlockState s;
                    if (water > 0 && dy > -water) {
                        s = WATER;
                    } else if (water > 0 && dy == -water) {
                        s = plan.bed();
                    } else if (dy == top) {
                        s = p.top();
                    } else if (dy > top - 1 - FILLER) {
                        s = p.filler();
                    } else {
                        s = p.body();
                    }
                    level.setBlock(at.set(x, y, z), s, 2);
                }
            }
        }
    }

    /**
     * The lake's channel to the rim, straight out on its spill side: water at the level through the crown, and on
     * the lip a fluid tick, so once the chunk is live the water runs over the edge and falls.
     */
    private void spill(WorldGenLevel level, BoundingBox box, IslandShape shape, IslandShape.Lake lake) {
        Direction d = Direction.from2DDataValue(lake.spill());
        BlockPos c = plan.origin();
        int x = lake.cx();
        int z = lake.cz();
        for (int i = 0; i < shape.extent() * 2; i++) {
            x += d.getStepX();
            z += d.getStepZ();
            if (!shape.inside(x, z)) {
                return;
            }
            if (lake.depthAt(shape, x, z) > 0) {
                continue;
            }
            boolean lip = !shape.inside(x + d.getStepX(), z + d.getStepZ());
            BlockPos w = c.offset(x, 0, z);
            if (box.isInside(w)) {
                level.setBlock(w, WATER, 2);
                for (int up = 1; up <= Math.max(0, shape.top(x, z)); up++) {
                    level.setBlock(w.above(up), AIR, 2);
                }
                if (lip) {
                    level.scheduleTick(w, Fluids.WATER, 0);
                }
            }
            if (lip) {
                return;
            }
        }
    }
}
