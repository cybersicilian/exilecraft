package com.cybersicilian.exile_wilderness.world.island;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A malignance's hold on one floating island ({@link Malignance}): the island's second piece, laid after the island
 * itself in every chunk it touches. Where the blight takes a column, the island's own top, soil and the first few
 * blocks of its rock become the source's, and the wild plant on it is gone. It only ever swaps the island's own
 * ground blocks, so a building, a chest, an ore or water in the way is left as it stands.
 */
public final class MalignancePiece extends StructurePiece {
    final IslandPlan plan;
    final Malignance.Blight blight;

    MalignancePiece(IslandPlan plan, Malignance.Blight blight) {
        super(SkyIslands.MALIGNANCE.get(), 0, plan.box());
        this.plan = plan;
        this.blight = blight;
    }

    public MalignancePiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(SkyIslands.MALIGNANCE.get(), tag);
        this.plan = IslandPlan.load(tag.getCompound("plan"));
        this.blight = Malignance.Blight.load(tag.getCompound("blight"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.put("plan", plan.save());
        tag.put("blight", blight.save());
    }

    /** The biome a start's island is painted with because a malignance rules it, where the dimension paints it. */
    static Optional<Holder<Biome>> paints(StructureStart start, HolderSet<Biome> painted) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof MalignancePiece m) {
                return m.blight.paints(m.plan.origin(), painted);
            }
        }
        return Optional.empty();
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        take(level, chunkBox, plan.shape(), plan.origin());
        for (IslandPlan.Islet islet : plan.islets()) {
            take(level, chunkBox, plan.isletShape(islet), plan.origin().offset(islet.dx(), islet.dy(), islet.dz()));
        }
    }

    /** One island's (or islet's) columns that fall in this chunk and that the blight takes. */
    private void take(WorldGenLevel level, BoundingBox box, IslandShape shape, BlockPos c) {
        Taint taint = blight.taint();
        IslandSpec.Palette own = plan.palette();
        IslandSpec.Palette to = blight.palette();
        int e = shape.extent();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), c.getX() - e); x <= Math.min(box.maxX(), c.getX() + e); x++) {
            for (int z = Math.max(box.minZ(), c.getZ() - e); z <= Math.min(box.maxZ(), c.getZ() + e); z++) {
                int dx = x - c.getX();
                int dz = z - c.getZ();
                if (taint.strength(x, z) <= 0 || !shape.inside(dx, dz) || shape.water(dx, dz) > 0) {
                    continue;
                }
                // Blotches a few blocks across with a ragged edge, the same whichever chunk draws them.
                double blot = 0.7 * shape.noise(dx, dz, 7, 41) + 0.3 * shape.hash(dx, dz, 42);
                if (!taint.takes(x, z, blot)) {
                    continue;
                }
                int top = shape.top(dx, dz);
                int rock = top - 1 - shape.soil(dx, dz);
                int lowest = Math.max(-shape.bottom(dx, dz), rock - taint.seep(x, z));
                for (int dy = top; dy >= lowest; dy--) {
                    at.set(x, c.getY() + dy, z);
                    if (!box.isInside(at)) {
                        continue;
                    }
                    BlockState here = level.getBlockState(at);
                    BlockState turned = turned(here, own, to, shape.stratum(dx, dy, dz));
                    if (turned != null) {
                        level.setBlock(at, turned, 2);
                    }
                }
                at.set(x, c.getY() + top + 1, z);
                if (box.isInside(at)) {
                    BlockState above = level.getBlockState(at);
                    for (BlockState wild : own.wild()) {
                        if (above.is(wild.getBlock())) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                            break;
                        }
                    }
                }
            }
        }
    }

    /** What one of the island's own ground blocks becomes, or null for a block that is not its ground. */
    private static BlockState turned(BlockState here, IslandSpec.Palette own, IslandSpec.Palette to, int stratum) {
        if (here.is(own.top().getBlock())) {
            return to.top();
        }
        if (here.is(own.filler().getBlock()) || here.is(Blocks.ROOTED_DIRT)) {
            return to.filler();
        }
        if (here.is(own.body().getBlock())) {
            return to.rock(stratum);
        }
        for (BlockState s : own.strata()) {
            if (here.is(s.getBlock())) {
                return to.rock(stratum);
            }
        }
        return null;
    }
}
