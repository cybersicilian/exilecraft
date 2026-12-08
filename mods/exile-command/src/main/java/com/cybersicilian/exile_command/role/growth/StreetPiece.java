package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_core.world.Trodden;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A generated settlement's streets worn into the ground (#2808): every cell of each street ({@link TownPlan.Plan#streets},
 * drawn {@link Districts#NARROW} as the founded road is) wears as its chunk generates, so a hamlet shows its street
 * before any mason paves it. The rule is a trail's, shared with Commons' trails ({@link Trodden}, #2816): grass and soil
 * to a dirt path, never sand, stone, mud or water, and a plant standing on it is trodden away. A surface street lies
 * on the ground under the generation heightmap, following it up and down as it bends ({@link StreetLine}). A cavern
 * town's street (#2816) lies on its chamber's floor, the block under {@code floor}, and wears its rock smooth to the
 * polished form ({@link Trodden}: cobbled deepslate to polished deepslate) wherever open floor is over it; under rock
 * nothing wears. A floor already paved polished, as the Undergarden's chambers are in polished depthrock, cannot wear
 * smoother, so its street is laid in the rock's bricks instead ({@link #setts}, #2826: polished depthrock to depthrock
 * bricks), the one visible tell its own blocks give. The road gang's paving lays its own surface over a surface street later. The piece also carries the
 * lines {@link SettlementFounding} draws as the town's roads.
 */
public final class StreetPiece extends StructurePiece {
    /** How far above and below the hall's floor the piece's box reaches: it only bounds which chunks lay it. */
    static final int RISE = 16;
    private static final String POLISHED = "polished_";

    /** The streets' lines, each its points as {x, z}. */
    final List<List<int[]>> lines;
    /** Whether the street lies on a cavern floor, and the floor's first open block. */
    final boolean cavern;
    final int floor;

    /** A surface settlement's streets, its hall's floor at {@code floor}. */
    StreetPiece(List<List<int[]>> streets, int floor) {
        this(streets, floor, false);
    }

    StreetPiece(List<List<int[]>> streets, int floor, boolean cavern) {
        super(Settlements.STREET.get(), 0, box(streets, floor));
        this.lines = streets.stream().filter(l -> l.size() >= 2).map(List::copyOf).toList();
        this.cavern = cavern;
        this.floor = floor;
    }

    public StreetPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.STREET.get(), tag);
        this.lines = tag.contains("lines") ? unflatten(tag.getIntArray("lines")) : runs(tag.getIntArray("runs"));
        this.cavern = tag.getBoolean("cavern");
        this.floor = tag.getInt("floor");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putIntArray("lines", flatten(lines));
        if (cavern) tag.putBoolean("cavern", true);
        tag.putInt("floor", floor);
    }

    /** The streets' lines, each its points as {x, z}. */
    List<List<int[]>> lines() {
        return lines;
    }

    /** The lines as one array: each line's point count, then its points' x and z. */
    static int[] flatten(List<List<int[]>> lines) {
        int n = 0;
        for (List<int[]> l : lines) n += 1 + 2 * l.size();
        int[] out = new int[n];
        int i = 0;
        for (List<int[]> l : lines) {
            out[i++] = l.size();
            for (int[] p : l) {
                out[i++] = p[0];
                out[i++] = p[1];
            }
        }
        return out;
    }

    static List<List<int[]>> unflatten(int[] flat) {
        List<List<int[]>> out = new ArrayList<>();
        for (int i = 0; i < flat.length; ) {
            int n = flat[i++];
            if (n < 0 || i + 2 * n > flat.length) break;
            List<int[]> line = new ArrayList<>(n);
            for (int k = 0; k < n; k++, i += 2) line.add(new int[] {flat[i], flat[i + 1]});
            if (n >= 2) out.add(List.copyOf(line));
        }
        return out;
    }

    /** A start saved by #2808 stored each line as its two ends, {ax, az, bx, bz}. */
    static List<List<int[]>> runs(int[] runs) {
        List<List<int[]>> out = new ArrayList<>();
        for (int i = 0; i + 3 < runs.length; i += 4) {
            out.add(List.of(new int[] {runs[i], runs[i + 1]}, new int[] {runs[i + 2], runs[i + 3]}));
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
        if (cavern) layFloor(level, chunkBox);
        else lay(level, chunkBox, Heightmap.Types.OCEAN_FLOOR_WG);
    }

    /**
     * Wears every street cell inside {@code area}: the top solid block under {@code surface} (the generation heightmap at
     * generation, before plants grow; a live one in a test) turns to a path.
     */
    void lay(WorldGenLevel level, BoundingBox area, Heightmap.Types surface) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        each(area, (x, z) -> Trodden.wear(level, p.set(x, level.getHeight(surface, x, z) - 1, z), false, Block.UPDATE_CLIENTS));
    }

    /**
     * Wears every street cell inside {@code area} on the cavern floor: the block under {@code floor}, soil or rock; a
     * polished floor, which cannot wear, takes its rock's bricks where open floor is over it ({@link #setts}).
     */
    void layFloor(WorldGenLevel level, BoundingBox area) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        each(area, (x, z) -> {
            if (Trodden.wear(level, p.set(x, floor - 1, z), true, Block.UPDATE_CLIENTS)) return;
            BlockState over = level.getBlockState(p.above());
            if (!level.getFluidState(p.above()).isEmpty() || !over.isAir() && !over.canBeReplaced()) return;
            setts(level.getBlockState(p)).ifPresent(s -> level.setBlock(p, s, Block.UPDATE_CLIENTS));
        });
    }

    /**
     * A polished rock's bricks in its own mod, by name ({@code polished_<rock>} to {@code <rock>_bricks}: polished depthrock
     * to depthrock bricks, polished deepslate to deepslate bricks); empty for anything else or where the mod has none.
     */
    static Optional<BlockState> setts(BlockState floor) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(floor.getBlock());
        if (!id.getPath().startsWith(POLISHED)) return Optional.empty();
        ResourceLocation bricks = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath().substring(POLISHED.length()) + "_bricks");
        return BuiltInRegistries.BLOCK.getOptional(bricks).filter(b -> b != floor.getBlock()).map(Block::defaultBlockState);
    }

    private void each(BoundingBox area, java.util.function.BiConsumer<Integer, Integer> cell) {
        for (List<int[]> line : lines) {
            TownPlan.cells(line).forEach((x, z) -> {
                if (x >= area.minX() && x <= area.maxX() && z >= area.minZ() && z <= area.maxZ()) cell.accept(x, z);
            });
        }
    }
}
