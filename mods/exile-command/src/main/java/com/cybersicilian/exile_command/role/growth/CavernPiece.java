package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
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
 * depth ({@link CavernSite} finds and scores it) and widens it round the buildings. Water and lava at its walls are sealed with
 * stone so nothing floods it. Both lay their share chunk by chunk, before the buildings.
 *
 * <p>#2662: a hub first carves its {@link Kind#HALL}, a cavern about 120 across and 40 high ({@link HubHollow}), and its
 * buildings' chamber stands inside it. In a layer with a roof of its own ({@link CavernSite.Settings#ceiling}, the
 * Undergarden) no mouth is cut. The walls and floor are the layer's own rock ({@code wall}, {@code paving}). Its lights
 * are lamps the town turns up and down by the local sun ({@link LampDay}): a post at the chamber's edge or a chain from
 * the hall's roof, holding a light block whose level is set ({@link #lamps}).
 *
 * <p>#2757: a hub under a layer's own roof also keeps a {@link Kind#LIFT}, Create's elevator from the hall's floor down
 * a shaft to a landing just over the seam rock at the layer's bottom ({@link HubLift}, laid by {@link HubLiftBlocks}).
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
    /** Lamps along the chamber's edge, one every this many blocks. */
    static final int LIGHT_EVERY = 8;
    /** How far up a hall lamp's chain may climb to reach the roof. */
    static final int CHAIN = 12;
    /** The stair's ring round its post, in walking order; each step is one up from the last. */
    static final int[][] RING = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};
    /** The first step is on the ring's east side, open to the chamber. */
    static final int START = 3;

    enum Kind { CHAMBER, MOUTH, HALL, LIFT }

    final Kind kind;
    /**
     * The chamber's floor (the first open block), and for the mouth the first open block over the ground above; for the
     * lift (#2757) the hall's floor and its bottom landing's floor, just over the seam rock.
     */
    final int floor, top;
    /** The site's score ({@link SiteScore.Score#marks}). */
    final int marks;
    /** Surface blocks per block here, for the lamp-day's sun ({@link CavernSite.Settings#sunScale}). */
    final int sunScale;
    /** The layer's rock for sealed walls, and for the floor. */
    final BlockState wall, paving;

    CavernPiece(Kind kind, BoundingBox box, int floor, int top, int marks) {
        this(kind, box, floor, top, marks, 1, CavernSite.DEFAULT_WALL, CavernSite.DEFAULT_PAVING);
    }

    CavernPiece(Kind kind, BoundingBox box, int floor, int top, int marks, int sunScale, BlockState wall, BlockState paving) {
        super(Settlements.CAVERN.get(), 0, box);
        this.kind = kind;
        this.floor = floor;
        this.top = top;
        this.marks = marks;
        this.sunScale = sunScale;
        this.wall = wall;
        this.paving = paving;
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
        this.marks = tag.getInt("marks");
        this.sunScale = Math.max(1, tag.getInt("sun_scale"));
        var blocks = ctx.registryAccess().lookupOrThrow(Registries.BLOCK);
        this.wall = tag.contains("wall") ? NbtUtils.readBlockState(blocks, tag.getCompound("wall")) : CavernSite.DEFAULT_WALL;
        this.paving = tag.contains("paving") ? NbtUtils.readBlockState(blocks, tag.getCompound("paving")) : CavernSite.DEFAULT_PAVING;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putString("kind", kind.name());
        tag.putInt("floor", floor);
        tag.putInt("top", top);
        tag.putInt("marks", marks);
        tag.putInt("sun_scale", sunScale);
        tag.put("wall", NbtUtils.writeBlockState(wall));
        tag.put("paving", NbtUtils.writeBlockState(paving));
    }

    /**
     * The chamber round these buildings (their footprints, the margin, air over the tallest), widened to at least
     * {@code span} across ({@link CavernSite#span}: a hamlet's ~40), and its mouth. {@code marks} is the site's score
     * ({@link SiteScore.Score#marks}), kept on the chamber for the founding. A hub's hall ({@code hall}) is carved
     * first, round ({@code x}, {@code z}); under a layer's own roof ({@code site.ceiling()}) there is no mouth.
     */
    static List<CavernPiece> hollow(List<SettlementPiece> buildings, int x, int z, int floor, int span, boolean hall, int marks,
                                    CavernSite.Settings site, ChunkGenerator gen, LevelHeightAccessor height, RandomState noise) {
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
        int[] wx = widen(minX - MARGIN - 1, maxX + MARGIN + 1, span), wz = widen(minZ - MARGIN - 1, maxZ + MARGIN + 1, span);
        BoundingBox chamber = new BoundingBox(wx[0], floor - 1, wz[0], wx[1], floor + tall + CLEAR + 1, wz[1]);
        List<CavernPiece> out = new ArrayList<>();
        if (hall) {
            BoundingBox h = new BoundingBox(x - HubHollow.RADIUS, floor - 1, z - HubHollow.RADIUS, x + HubHollow.RADIUS,
                    floor + HubHollow.WALL + HubHollow.HEIGHT + CHAIN, z + HubHollow.RADIUS);
            out.add(new CavernPiece(Kind.HALL, h, floor, floor, marks, site.sunScale(), site.wall(), site.paving()));
        }
        int cx = chamber.minX() - 1, cz = (chamber.minZ() + chamber.maxZ()) / 2;
        int top = site.ceiling() ? floor
                : gen.getFirstOccupiedHeight(cx, cz, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, height, noise) + 1;
        out.add(new CavernPiece(Kind.CHAMBER, chamber, floor, top, marks, site.sunScale(), site.wall(), site.paving()));
        // A hub under a layer's own roof keeps a lift from its hall to the seam at the layer's bottom (#2757).
        if (hall && site.ceiling()) {
            HubHollow shape = new HubHollow(x, floor, z, BlockPos.asLong(x, floor, z) * 0x9E3779B97F4A7C15L);
            HubLift.site(shape, chamber.minX(), chamber.maxX(), chamber.minZ(), chamber.maxZ(), HubLift.bottomOver(height.getMinBuildHeight()))
                    .ifPresent(l -> {
                        int[] b = l.box();
                        out.add(new CavernPiece(Kind.LIFT, new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]), l.floor(), l.bottom(), marks,
                                site.sunScale(), site.wall(), site.paving()));
                    });
        }
        if (!site.ceiling()) {
            BoundingBox mouth = new BoundingBox(cx - 2, floor, cz - 2, cx + 2, Math.max(top, floor) + 1, cz + 2);
            out.add(new CavernPiece(Kind.MOUTH, mouth, floor, top, marks, site.sunScale(), site.wall(), site.paving()));
        }
        return out;
    }

    /** The hub's hall as {@link HubHollow} reads it: centred in its box, seeded by where it stands. */
    HubHollow shape() {
        BoundingBox b = getBoundingBox();
        int x = (b.minX() + b.maxX()) / 2, z = (b.minZ() + b.maxZ()) / 2;
        return new HubHollow(x, floor, z, BlockPos.asLong(x, floor, z) * 0x9E3779B97F4A7C15L);
    }

    /**
     * Where this piece's lamps hold their light (the light block whose level {@link LampDay} sets): the chamber's edge
     * posts, or the hall's great lamps under its roof. The mouth's lantern at the ground keeps its own light.
     */
    List<BlockPos> lamps() {
        List<BlockPos> out = new ArrayList<>();
        BoundingBox b = getBoundingBox();
        if (kind == Kind.HALL) {
            for (int[] l : shape().lamps()) out.add(new BlockPos(l[0], l[1], l[2]));
        } else if (kind == Kind.CHAMBER) {
            for (int x = b.minX() + 1; x <= b.maxX() - 1; x++) {
                for (int z = b.minZ() + 1; z <= b.maxZ() - 1; z++) {
                    boolean edge = x == b.minX() + 1 || x == b.maxX() - 1 || z == b.minZ() + 1 || z == b.maxZ() - 1;
                    if (edge && Math.floorMod(x + z, LIGHT_EVERY) == 0) out.add(new BlockPos(x, floor + 1, z));
                }
            }
        }
        return out;
    }

    /** The lift's geometry, for a {@link Kind#LIFT}: centred in its box, from {@code floor} down to {@code top}. */
    HubLift lift() {
        BoundingBox b = getBoundingBox();
        return new HubLift((b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2, floor, top);
    }

    /** {@code lo}..{@code hi} grown evenly about its middle to at least {@code span} blocks. */
    static int[] widen(int lo, int hi, int span) {
        if (hi - lo + 1 >= span) return new int[] {lo, hi};
        int from = (lo + hi) / 2 - span / 2;
        return new int[] {from, from + span - 1};
    }

    /** Where the path network ends (#2661): the ground just outside the stair's shaft, so no path is laid into it. */
    BlockPos gate() {
        BoundingBox b = getBoundingBox();
        return new BlockPos(b.minX() - 1, top, b.minZ() + 2);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        switch (kind) {
            case CHAMBER -> chamber(level, chunkBox);
            case MOUTH -> mouth(level, chunkBox);
            case HALL -> hall(level, chunkBox);
            case LIFT -> HubLiftBlocks.lay(level, lift(), wall, paving, chunkBox);
        }
    }

    /** A lamp's light at its first level, the lamp-day's night; {@link LampDay} turns it up from there. */
    static BlockState light() {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, LampDay.NIGHT);
    }

    /**
     * The hub's hall (#2662): open where {@link HubHollow} is, the layer's rock laid as floor under the open floor, water
     * and lava inside the shape's shell sealed with its wall rock, and the great lamps hung on chains from the roof.
     */
    void hall(WorldGenLevel level, BoundingBox chunkBox) {
        HubHollow shape = shape();
        BoundingBox b = getBoundingBox();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(b.minX(), chunkBox.minX()); x <= Math.min(b.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(b.minZ(), chunkBox.minZ()); z <= Math.min(b.maxZ(), chunkBox.maxZ()); z++) {
                if (shape.open(x, floor, z)) level.setBlock(p.set(x, floor - 1, z), paving, 2);
                for (int y = floor; y <= shape.top(); y++) {
                    p.set(x, y, z);
                    if (level.getBlockState(p).is(Blocks.BEDROCK)) continue;   // a layer's roof stays whole
                    if (shape.open(x, y, z)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    else if (shape.shell(x, y, z) && !level.getBlockState(p).getFluidState().isEmpty()) level.setBlock(p, wall, 2);
                }
            }
        }
        for (BlockPos lamp : lamps()) {
            if (!chunkBox.isInside(lamp)) continue;
            level.setBlock(lamp, light(), 2);
            for (int h = 1; h <= CHAIN; h++) {
                if (!chunkBox.isInside(p.set(lamp.getX(), lamp.getY() + h, lamp.getZ())) || !level.getBlockState(p).isAir()) break;
                level.setBlock(p, Blocks.CHAIN.defaultBlockState(), 2);
            }
        }
    }

    /** Air inside, a floor under it, its walls and roof sealed where water or lava would come in, lamps round the edge. */
    void chamber(WorldGenLevel level, BoundingBox chunkBox) {
        BoundingBox b = getBoundingBox();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(b.minX(), chunkBox.minX()); x <= Math.min(b.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(b.minZ(), chunkBox.minZ()); z <= Math.min(b.maxZ(), chunkBox.maxZ()); z++) {
                boolean wall = x == b.minX() || x == b.maxX() || z == b.minZ() || z == b.maxZ();
                for (int y = b.minY(); y <= b.maxY(); y++) {
                    p.set(x, y, z);
                    if (level.getBlockState(p).is(Blocks.BEDROCK)) continue;   // a layer's roof stays whole (#2662)
                    if (y == b.minY()) level.setBlock(p, paving, 2);
                    else if (wall || y == b.maxY()) {
                        if (!level.getBlockState(p).getFluidState().isEmpty()) level.setBlock(p, this.wall, 2);
                    } else level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        // The edge lamps: a post of the wall rock holding the light the lamplighter turns (LampDay).
        for (BlockPos lamp : lamps()) {
            if (!chunkBox.isInside(lamp)) continue;
            level.setBlock(lamp.below(), this.wall, 2);
            level.setBlock(lamp, light(), 2);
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
