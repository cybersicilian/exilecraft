package com.cybersicilian.exile_command.role.growth;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A sky bridge between two isles of a sky settlement (#3589; {@link SkyBridge} decides every column): planks, a
 * bottom slab where the deck climbs half a block, and a fence on the rail columns. Laid after the isles: its ends are a
 * plank threshold two blocks into each rim.
 */
public final class SkyBridgePiece extends StructurePiece {
    final SkyBridge bridge;
    final SkySite.Dock timber;
    private Map<Long, SkyBridge.Cell> cells;

    SkyBridgePiece(SkyBridge bridge, SkySite.Dock timber) {
        super(Settlements.SKY_BRIDGE.get(), 0, box(bridge));
        this.bridge = bridge;
        this.timber = timber;
    }

    public SkyBridgePiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.SKY_BRIDGE.get(), tag);
        int[] at = tag.getIntArray("ends");
        this.bridge = at.length >= 9 ? new SkyBridge(at[0], at[1], at[2], at[3], at[4], at[5], at[6], at[7], at[8])
                : new SkyBridge(at[0], at[1], at[2], at[3], at[4], at[5]);
        this.timber = SkyIslePiece.timber(ctx.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putIntArray("ends", new int[] {bridge.x0(), bridge.y0(), bridge.z0(), bridge.x1(), bridge.y1(), bridge.z1(),
                bridge.bow(), bridge.wind(), bridge.sag()});
        SkyIslePiece.timber(timber, tag);
    }

    static BoundingBox box(SkyBridge b) {
        int pad = SkyBridge.RAIL + 1 + Math.abs(b.bow()) + Math.abs(b.wind());   // it winds to either side
        return new BoundingBox(Math.min(b.x0(), b.x1()) - pad, b.lowest() - 1, Math.min(b.z0(), b.z1()) - pad,
                Math.max(b.x0(), b.x1()) + pad, Math.max(b.y0(), b.y1()) + 2, Math.max(b.z0(), b.z1()) + pad);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        if (cells == null) cells = bridge.cells();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        cells.forEach((key, cell) -> {
            int x = SkyBridge.x(key), z = SkyBridge.z(key);
            if (x < chunkBox.minX() || x > chunkBox.maxX() || z < chunkBox.minZ() || z > chunkBox.maxZ()) return;
            BlockState deck = cell.slab() ? timber.slab() : timber.planks();
            level.setBlock(p.set(x, cell.y(), z), deck, 2);
            if (cell.rail()) {
                level.setBlock(p.setY(cell.y() + 1), timber.fence(), 2);
                level.getChunk(p).markPosForPostprocessing(p.immutable());   // the rails join once the chunk is live
            }
        });
    }
}
