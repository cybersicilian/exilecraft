package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Districts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A generated settlement's streets worn into the ground (#2808): every cell of each street ({@link TownPlan.Plan#streets},
 * drawn {@link Districts#NARROW} as the founded road is) turns its topsoil to a
 * dirt path as its chunk generates, so a hamlet shows its street before any mason paves it. The rule is a trail's
 * ({@code RoadWorks.wear} in Commons, #2699): grass and soil only, never sand, stone, mud or water, and a plant standing
 * on it is trodden away. The road gang's paving lays its own surface over it later. Surface settlements only: in a
 * cavern the heightmap is the ground above it. The piece also carries the lines {@link SettlementFounding} draws as the
 * town's roads.
 */
public final class StreetPiece extends StructurePiece {
    /** How far above and below the hall's floor the piece's box reaches: it only bounds which chunks lay it. */
    static final int RISE = 16;

    /** The streets' lines as straight runs, {ax, az, bx, bz} each, flattened. */
    final int[] runs;

    StreetPiece(List<List<int[]>> streets, int floor) {
        super(Settlements.STREET.get(), 0, box(streets, floor));
        this.runs = flatten(streets);
    }

    public StreetPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.STREET.get(), tag);
        this.runs = tag.getIntArray("runs");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putIntArray("runs", runs);
    }

    /** The streets' lines, each its two ends as {x, z}. */
    List<List<int[]>> lines() {
        List<List<int[]>> out = new ArrayList<>();
        for (int i = 0; i + 3 < runs.length; i += 4) {
            out.add(List.of(new int[] {runs[i], runs[i + 1]}, new int[] {runs[i + 2], runs[i + 3]}));
        }
        return out;
    }

    /** Each line's first and last point: a generated street is straight ({@link TownPlan}). */
    static int[] flatten(List<List<int[]>> streets) {
        List<List<int[]>> runs = streets.stream().filter(l -> l.size() >= 2).toList();
        int[] out = new int[runs.size() * 4];
        for (int i = 0; i < runs.size(); i++) {
            int[] a = runs.get(i).get(0), b = runs.get(i).get(runs.get(i).size() - 1);
            out[4 * i] = a[0];
            out[4 * i + 1] = a[1];
            out[4 * i + 2] = b[0];
            out[4 * i + 3] = b[1];
        }
        return out;
    }

    /** Every street's cells, with a margin of one, from {@code RISE} under the floor to {@code RISE} over it. */
    static BoundingBox box(List<List<int[]>> streets, int floor) {
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (List<int[]> line : streets) {
            for (int[] p : line) {
                x0 = Math.min(x0, p[0]);
                z0 = Math.min(z0, p[1]);
                x1 = Math.max(x1, p[0]);
                z1 = Math.max(z1, p[1]);
            }
        }
        int pad = 1 + Districts.NARROW / 2;
        return new BoundingBox(x0 - pad, floor - RISE, z0 - pad, x1 + pad, floor + RISE, z1 + pad);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        lay(level, chunkBox, Heightmap.Types.OCEAN_FLOOR_WG);
    }

    /**
     * Wears every street cell inside {@code area}: the top solid block under {@code surface} (the generation heightmap at
     * generation, before plants grow; a live one in a test) turns to a path.
     */
    void lay(WorldGenLevel level, BoundingBox area, Heightmap.Types surface) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (List<int[]> line : lines()) {
            TownPlan.cells(line).forEach((x, z) -> {
                if (x < area.minX() || x > area.maxX() || z < area.minZ() || z > area.maxZ()) return;
                wear(level, p.set(x, level.getHeight(surface, x, z) - 1, z));
            });
        }
    }

    /** Wears one column's topsoil to a dirt path, as a trail is worn: grass and soil only, not under water, a plant on it trodden away. */
    static void wear(WorldGenLevel level, BlockPos.MutableBlockPos ground) {
        BlockState top = level.getBlockState(ground);
        if (!wears(top)) return;
        BlockPos above = ground.above();
        BlockState over = level.getBlockState(above);
        if (!level.getFluidState(above).isEmpty() || !over.isAir() && !over.canBeReplaced()) return;
        if (!over.isAir()) level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(ground, Blocks.DIRT_PATH.defaultBlockState(), 2);
    }

    /** Whether feet wear this to a path: {@code RoadWorks.wearSegment}'s rule (soil, not a path already or mud). */
    static boolean wears(BlockState top) {
        return top.is(BlockTags.DIRT) && !top.is(Blocks.DIRT_PATH) && !top.is(Blocks.MUD);
    }
}
