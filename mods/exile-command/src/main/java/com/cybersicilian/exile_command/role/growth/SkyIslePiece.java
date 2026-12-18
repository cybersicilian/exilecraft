package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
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

/**
 * One isle of a sky settlement (#3589, docs/sky-cities.md): the ground one building stands on, laid chunk by chunk
 * before the buildings ({@link SkyIsle} decides every block; {@link SkyCluster} sets the isles out). One isle of the
 * town keeps the dock: a jetty run out over the rim to a mooring mast, where airships berth and flyers land. Other
 * built isles keep a landing ledge and garden isles a roost spire ({@link SkyWorks}). The jetty's landward end is the town's gate ({@link #gate}), as a
 * cavern town's mouth is: the path network ends there. Everything the start chose is saved with the piece, so every
 * chunk lays the same isle.
 */
public final class SkyIslePiece extends StructurePiece {
    /** The jetty: how far it runs past the rim, how far it starts inside it, half its width, and its mast's height. */
    static final int JETTY = 14, LANDWARD = 3, HALF = 2, MAST = 7;

    final SkyIsle isle;
    final SkySite.Palette palette;
    final SkySite.Dock dock;
    /** The side the jetty runs out on; null on an isle without the dock. */
    @javax.annotation.Nullable
    final Direction side;

    /** The side its landing ledge runs out on, as a Direction's 2D value, or -1; and whether a roost spire stands on it. */
    final int ledge;
    final boolean perch;
    /** The lie of its top. */
    final SkyRelief relief;
    /** The seed of the Wayworks land its relief reads, when it reads one. */
    final long land;
    private List<SkyWorks.Cell> works;

    SkyIslePiece(SkyIsle isle, SkySite.Palette palette, SkySite.Dock dock, @javax.annotation.Nullable Direction side,
                 int ledge, boolean perch, SkyRelief relief, long land) {
        super(Settlements.SKY_ISLE.get(), 0, box(isle));
        this.isle = isle;
        this.palette = palette;
        this.dock = dock;
        this.side = side;
        this.ledge = ledge;
        this.perch = perch;
        this.relief = relief;
        this.land = land;
    }

    /** Whether this isle keeps the town's dock. */
    boolean docked() {
        return side != null;
    }

    /** The timber of a dock or a bridge, read from a piece's tag and written to it. */
    static SkySite.Dock timber(net.minecraft.core.HolderGetter<net.minecraft.world.level.block.Block> blocks, CompoundTag tag) {
        return new SkySite.Dock(NbtUtils.readBlockState(blocks, tag.getCompound("planks")),
                tag.contains("slab") ? NbtUtils.readBlockState(blocks, tag.getCompound("slab")) : SkySite.Dock.DEFAULT.slab(),
                NbtUtils.readBlockState(blocks, tag.getCompound("fence")), NbtUtils.readBlockState(blocks, tag.getCompound("post")));
    }

    static void timber(SkySite.Dock dock, CompoundTag tag) {
        tag.put("planks", NbtUtils.writeBlockState(dock.planks()));
        tag.put("slab", NbtUtils.writeBlockState(dock.slab()));
        tag.put("fence", NbtUtils.writeBlockState(dock.fence()));
        tag.put("post", NbtUtils.writeBlockState(dock.post()));
    }

    public SkyIslePiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.SKY_ISLE.get(), tag);
        this.isle = new SkyIsle(tag.getInt("cx"), tag.getInt("cz"), tag.getInt("a"), tag.getInt("b"), tag.getInt("floor"),
                tag.getInt("depth"), tag.getLong("seed"));
        var blocks = ctx.registryAccess().lookupOrThrow(Registries.BLOCK);
        List<BlockState> strata = new ArrayList<>();
        for (Tag t : tag.getList("strata", Tag.TAG_COMPOUND)) strata.add(NbtUtils.readBlockState(blocks, (CompoundTag) t));
        if (strata.isEmpty()) strata.addAll(SkySite.Palette.DEFAULT.strata());
        this.palette = new SkySite.Palette(NbtUtils.readBlockState(blocks, tag.getCompound("top")),
                NbtUtils.readBlockState(blocks, tag.getCompound("filler")), List.copyOf(strata));
        this.dock = timber(blocks, tag);
        this.side = tag.contains("side") ? Direction.from2DDataValue(tag.getInt("side")) : null;
        this.ledge = tag.contains("ledge") ? tag.getInt("ledge") : -1;
        this.perch = tag.getBoolean("perch");
        this.relief = tag.contains("amp") ? new SkyRelief(tag.getIntArray("flats"), tag.getIntArray("spots"), tag.getInt("amp"),
                tag.getInt("dip"), tag.getBoolean("wet"), isle.seed(),
                tag.contains("land") ? com.cybersicilian.exile_core.world.gen.WayworksRelief.land(tag.getLong("land")) : null,
                tag.getInt("base")) : SkyRelief.LEVEL;
        this.land = tag.getLong("land");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putInt("cx", isle.cx());
        tag.putInt("cz", isle.cz());
        tag.putInt("a", isle.a());
        tag.putInt("b", isle.b());
        tag.putInt("floor", isle.floor());
        tag.putInt("depth", isle.depth());
        tag.putLong("seed", isle.seed());
        tag.put("top", NbtUtils.writeBlockState(palette.top()));
        tag.put("filler", NbtUtils.writeBlockState(palette.filler()));
        ListTag strata = new ListTag();
        for (BlockState s : palette.strata()) strata.add(NbtUtils.writeBlockState(s));
        tag.put("strata", strata);
        timber(dock, tag);
        if (side != null) tag.putInt("side", side.get2DDataValue());
        if (ledge >= 0) tag.putInt("ledge", ledge);
        if (perch) tag.putBoolean("perch", true);
        if (relief.amp() > 0 || relief.dip() > 0) {
            tag.putIntArray("flats", relief.flats());
            tag.putIntArray("spots", relief.spots());
            tag.putInt("amp", relief.amp());
            tag.putInt("dip", relief.dip());
            tag.putBoolean("wet", relief.wet());
            if (relief.land() != null) {   // Wayworks' land is asked for again by its seed
                tag.putLong("land", land);
                tag.putInt("base", relief.base());
            }
        }
    }

    /** The isle's whole reach, the jetty's run on every side (whichever it takes), from the deepest lobe to a spire's lantern. */
    static BoundingBox box(SkyIsle isle) {
        int rx = isle.reachX() + JETTY + 1, rz = isle.reachZ() + JETTY + 1;
        return new BoundingBox(isle.cx() - rx, isle.floor() - isle.deepest(), isle.cz() - rz,
                isle.cx() + rx, isle.floor() + Math.max(MAST + 1, SkyWorks.TOP), isle.cz() + rz);
    }

    /** How far from the isle's middle its ground ends on the jetty's side (the docked isle only). */
    int rim() {
        return isle.rim(side.getStepX(), side.getStepZ());
    }

    /** The town's gate: the first open block at the jetty's landward end, on the isle. */
    BlockPos gate() {
        int d = rim() - LANDWARD;
        return new BlockPos(isle.cx() + side.getStepX() * d, isle.floor(), isle.cz() + side.getStepZ() * d);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        BoundingBox b = getBoundingBox();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = isle.floor() - 1;
        for (int x = Math.max(b.minX(), chunkBox.minX()); x <= Math.min(b.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(b.minZ(), chunkBox.minZ()); z <= Math.min(b.maxZ(), chunkBox.maxZ()); z++) {
                int bottom = isle.bottom(x, z);
                if (bottom == Integer.MAX_VALUE) continue;
                int rise = relief.rise(isle, x, z), surface = top + rise;
                boolean tarn = relief.tarn(rise);
                for (int y = bottom; y <= surface; y++) {
                    // a knoll's crown is bare rock, a tarn's bed is soil
                    BlockState state = y == surface && relief.crag(rise) ? palette.strata().get(isle.band(x, y, z, palette.strata().size()))
                            : y == surface && tarn ? palette.filler() : block(x, y, z, surface);
                    level.setBlock(p.set(x, y, z), state, 2);
                }
                for (int y = surface + 1; tarn && y <= top; y++) level.setBlock(p.set(x, y, z), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        if (side != null) jetty(level, chunkBox);
        if (works == null) {
            works = new ArrayList<>();
            if (ledge >= 0) works.addAll(SkyWorks.ledge(isle, ledge));
            if (perch) works.addAll(SkyWorks.perch(isle));
        }
        for (SkyWorks.Cell c : works) {   // the flyers' works: a landing ledge, a roost spire
            if (!chunkBox.isInside(p.set(c.x(), c.y(), c.z()))) continue;
            level.setBlock(p, switch (c.kind()) {
                case PLANKS -> dock.planks();
                case FENCE -> dock.fence();
                case POST -> dock.post();
                case LANTERN -> Blocks.LANTERN.defaultBlockState();
            }, 2);
            if (c.kind() == SkyWorks.Kind.FENCE) level.getChunk(p).markPosForPostprocessing(p.immutable());
        }
    }

    /** The isle's block at a spot: its top, {@link SkyIsle#SOIL} of soil, then the rock in its bands. */
    BlockState block(int x, int y, int z, int top) {
        if (y == top) return palette.top();
        if (y >= top - SkyIsle.SOIL) return palette.filler();
        return palette.strata().get(isle.band(x, y, z, palette.strata().size()));
    }

    /**
     * The jetty: a deck five wide, level with the isle's top, from {@link #LANDWARD} inside the rim to {@link #JETTY}
     * past it, railed on both sides where it is over the air, and at its end the mooring mast with a lantern on top.
     */
    void jetty(WorldGenLevel level, BoundingBox chunkBox) {
        int rim = rim(), deck = isle.floor() - 1, sx = side.getStepX(), sz = side.getStepZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int d = rim - LANDWARD; d <= rim + JETTY; d++) {
            for (int w = -HALF; w <= HALF; w++) {
                // across the jetty: the side's clockwise turn
                int x = isle.cx() + sx * d - sz * w, z = isle.cz() + sz * d + sx * w;
                if (!chunkBox.isInside(p.set(x, deck, z))) continue;
                boolean ground = isle.on(x, z);
                if (!ground) level.setBlock(p, dock.planks(), 2);
                boolean end = d == rim + JETTY;
                if (!ground && (Math.abs(w) == HALF || end) && !(end && w == 0)) {
                    level.setBlock(p.setY(deck + 1), dock.fence(), 2);
                    level.getChunk(p).markPosForPostprocessing(p.immutable());   // the rails join once the chunk is live
                }
                if (end && w == 0) {
                    for (int y = 1; y <= MAST; y++) level.setBlock(p.setY(deck + y), dock.post(), 2);
                    level.setBlock(p.setY(deck + MAST + 1), Blocks.LANTERN.defaultBlockState(), 2);
                }
            }
        }
    }
}
