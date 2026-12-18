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
 * town keeps the dock: a jetty run out over the rim to a mooring mast, where airships berth and flyers land. The jetty's landward end is the town's gate ({@link #gate}), as a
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

    SkyIslePiece(SkyIsle isle, SkySite.Palette palette, SkySite.Dock dock, @javax.annotation.Nullable Direction side) {
        super(Settlements.SKY_ISLE.get(), 0, box(isle));
        this.isle = isle;
        this.palette = palette;
        this.dock = dock;
        this.side = side;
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
    }

    /** The isle's whole reach, the jetty's run on every side (whichever it takes), from the deepest lobe to the mast's lantern. */
    static BoundingBox box(SkyIsle isle) {
        int rx = isle.reachX() + JETTY + 1, rz = isle.reachZ() + JETTY + 1;
        return new BoundingBox(isle.cx() - rx, isle.floor() - isle.deepest(), isle.cz() - rz,
                isle.cx() + rx, isle.floor() + MAST + 1, isle.cz() + rz);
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
                for (int y = bottom; y <= top; y++) level.setBlock(p.set(x, y, z), block(x, y, z, top), 2);
            }
        }
        if (side != null) jetty(level, chunkBox);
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
