package com.cybersicilian.exile_command.role.growth;

import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The hollow of a cavern settlement (#2661, docs/cavern-towns.md § The site): the chamber its buildings stand in, and
 * its mouth, a spiral stair cut up from the chamber to the open ground over it (the path network ends there, so roads
 * and the map treat the mouth as the town's gate). The chamber takes a cave where the deepslate has one at a fitting
 * depth and widens it round the buildings; where there is none it cuts one. Water and lava at its walls are sealed with
 * stone so nothing floods it. Both lay their share chunk by chunk, before the buildings.
 */
public final class CavernPiece extends StructurePiece {
    /** The deepest a cavern town stands: above the lava that lies under y -54 in the deepslate. */
    static final int LOWEST = -48;
    /** The highest: in the deepslate, under the stone layer. */
    static final int HIGHEST = -8;
    /** Rock kept over a cavern town at least, so it is a cave and not a quarry. */
    static final int ROOF = 40;
    /** Open floor kept round the buildings, and air over the tallest of them. */
    static final int MARGIN = 3, CLEAR = 3;
    /** Lanterns along the chamber's edge, one every this many blocks. */
    static final int LIGHT_EVERY = 8;
    /** The stair's ring round its post, in walking order; each step is one up from the last. */
    static final int[][] RING = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};
    /** The first step is on the ring's east side, open to the chamber. */
    static final int START = 3;

    enum Kind { CHAMBER, MOUTH }

    final Kind kind;
    /** The chamber's floor (the first open block), and for the mouth the first open block over the ground above. */
    final int floor, top;

    private CavernPiece(Kind kind, BoundingBox box, int floor, int top) {
        super(Settlements.CAVERN.get(), 0, box);
        this.kind = kind;
        this.floor = floor;
        this.top = top;
    }

    public CavernPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.CAVERN.get(), tag);
        Kind k;
        try {
            k = Kind.valueOf(tag.getString("kind"));
        } catch (IllegalArgumentException e) {
            k = Kind.CHAMBER;
        }
        this.kind = k;
        this.floor = tag.getInt("floor");
        this.top = tag.getInt("top");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putString("kind", kind.name());
        tag.putInt("floor", floor);
        tag.putInt("top", top);
    }

    /**
     * The floor a cavern town at this column stands on: the first cave floor going down through the deepslate band
     * ({@link #HIGHEST} to {@link #LOWEST}, with {@link #ROOF} of rock over it), or, with no cave there, a depth the seed
     * picks in the band. Empty where the band does not fit under the ground.
     */
    static OptionalInt floor(ChunkGenerator gen, int x, int z, LevelHeightAccessor height, RandomState noise, int ground, long seed) {
        int lo = Math.max(height.getMinBuildHeight() + 8, LOWEST), hi = Math.min(HIGHEST, ground - ROOF);
        if (hi < lo) return OptionalInt.empty();
        NoiseColumn column = gen.getBaseColumn(x, z, height, noise);
        for (int y = hi; y >= lo; y--) {
            BlockState at = column.getBlock(y), under = column.getBlock(y - 1);
            if (at.isAir() && !under.isAir() && under.getFluidState().isEmpty()) return OptionalInt.of(y);
        }
        return OptionalInt.of(lo + (int) Math.floorMod(seed, (long) (hi - lo + 1)));
    }

    /** The chamber round these buildings (their footprints, the margin, air over the tallest), and its mouth. */
    static List<CavernPiece> hollow(List<SettlementPiece> buildings, int floor, ChunkGenerator gen, LevelHeightAccessor height, RandomState noise) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE, tall = 0;
        for (SettlementPiece b : buildings) {
            BoundingBox box = b.getBoundingBox();
            minX = Math.min(minX, box.minX());
            minZ = Math.min(minZ, box.minZ());
            maxX = Math.max(maxX, box.maxX());
            maxZ = Math.max(maxZ, box.maxZ());
            tall = Math.max(tall, b.size.getY());
        }
        // The chamber with its shell: a block of floor under it and a block of wall and roof round it.
        BoundingBox chamber = new BoundingBox(minX - MARGIN - 1, floor - 1, minZ - MARGIN - 1,
                maxX + MARGIN + 1, floor + tall + CLEAR + 1, maxZ + MARGIN + 1);
        int cx = chamber.minX() - 1, cz = (chamber.minZ() + chamber.maxZ()) / 2;
        int top = gen.getFirstOccupiedHeight(cx, cz, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, height, noise) + 1;
        BoundingBox mouth = new BoundingBox(cx - 2, floor, cz - 2, cx + 2, Math.max(top, floor) + 1, cz + 2);
        return List.of(new CavernPiece(Kind.CHAMBER, chamber, floor, top), new CavernPiece(Kind.MOUTH, mouth, floor, top));
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        if (kind == Kind.CHAMBER) chamber(level, chunkBox);
        else mouth(level, chunkBox);
    }

    /** Air inside, a floor under it, its walls and roof sealed where water or lava would come in, lanterns round the edge. */
    void chamber(WorldGenLevel level, BoundingBox chunkBox) {
        BoundingBox b = getBoundingBox();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(b.minX(), chunkBox.minX()); x <= Math.min(b.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(b.minZ(), chunkBox.minZ()); z <= Math.min(b.maxZ(), chunkBox.maxZ()); z++) {
                boolean wall = x == b.minX() || x == b.maxX() || z == b.minZ() || z == b.maxZ();
                for (int y = b.minY(); y <= b.maxY(); y++) {
                    p.set(x, y, z);
                    if (y == b.minY()) level.setBlock(p, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 2);
                    else if (wall || y == b.maxY()) {
                        if (!level.getBlockState(p).getFluidState().isEmpty()) level.setBlock(p, Blocks.DEEPSLATE.defaultBlockState(), 2);
                    } else level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
                boolean edge = x == b.minX() + 1 || x == b.maxX() - 1 || z == b.minZ() + 1 || z == b.maxZ() - 1;
                if (edge && !wall && Math.floorMod(x + z, LIGHT_EVERY) == 0) {
                    level.setBlock(p.set(x, floor, z), Blocks.LANTERN.defaultBlockState(), 2);
                }
            }
        }
    }

    /**
     * The stair: a post of polished deepslate up the middle with a lantern on top at the ground, and one step round it per
     * block of height, from the chamber floor to the ground over it. The rock round the shaft is sealed against water.
     */
    void mouth(WorldGenLevel level, BoundingBox chunkBox) {
        BoundingBox b = getBoundingBox();
        int cx = b.minX() + 2, cz = b.minZ() + 2;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = b.minX(); x <= b.maxX(); x++) {
            for (int z = b.minZ(); z <= b.maxZ(); z++) {
                if (Math.abs(x - cx) < 2 && Math.abs(z - cz) < 2) continue;
                for (int y = floor; y < top; y++) {
                    if (chunkBox.isInside(p.set(x, y, z)) && !level.getBlockState(p).getFluidState().isEmpty()) {
                        level.setBlock(p, Blocks.DEEPSLATE.defaultBlockState(), 2);
                    }
                }
            }
        }
        for (int y = floor; y < top; y++) {
            if (chunkBox.isInside(p.set(cx, y, cz))) level.setBlock(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
        }
        if (chunkBox.isInside(p.set(cx, top, cz))) level.setBlock(p, Blocks.LANTERN.defaultBlockState(), 2);
        for (int i = 0; floor + i < top; i++) {
            int[] at = RING[(START + i) % RING.length], next = RING[(START + i + 1) % RING.length];
            Direction up = Direction.fromDelta(next[0] - at[0], 0, next[1] - at[1]);
            int x = cx + at[0], z = cz + at[1], y = floor + i;
            if (chunkBox.isInside(p.set(x, y, z))) {
                level.setBlock(p, Blocks.COBBLED_DEEPSLATE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,
                        up == null ? Direction.NORTH : up), 2);
            }
            for (int h = 1; h <= 3; h++) {
                if (chunkBox.isInside(p.set(x, y + h, z))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
