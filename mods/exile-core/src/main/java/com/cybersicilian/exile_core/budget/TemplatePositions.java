package com.cybersicilian.exile_core.budget;

import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Share immutable local positions and untagged block records only during template decoding. */
public final class TemplatePositions {
    private static final int EDGE = 48, HEIGHT = 32;
    // An expiry sweep can run even when the client optimization is disabled.
    private static final class Coordinates {
        static final AtomicReferenceArray<BlockPos> TABLE = new AtomicReferenceArray<>(EDGE * EDGE * HEIGHT);
    }

    private static final int SLOTS = 1 << 16;
    private static volatile AtomicReferenceArray<StructureBlockInfo> records;

    private TemplatePositions() {}

    private static int index(int x, int y, int z) {
        if ((x | y | z) < 0 || x >= EDGE || z >= EDGE || y >= HEIGHT) return -1;
        return (y * EDGE + z) * EDGE + x;
    }

    public static BlockPos get(int x, int y, int z) {
        int index = index(x, y, z);
        if (index < 0) return new BlockPos(x, y, z);
        var positions = Coordinates.TABLE;
        BlockPos hit = positions.get(index);
        if (hit != null) return hit;
        BlockPos fresh = new BlockPos(x, y, z);
        BlockPos before = positions.compareAndExchange(index, null, fresh);
        return before == null ? fresh : before;
    }

    /** Only share plain immutable records from loadPalette. Never retain block entity data. */
    public static StructureBlockInfo block(BlockPos pos, BlockState state, CompoundTag tag) {
        if (tag != null || state == null || pos == null || pos.getClass() != BlockPos.class)
            return new StructureBlockInfo(pos, state, tag);
        int index = index(pos.getX(), pos.getY(), pos.getZ());
        if (index < 0) return new StructureBlockInfo(pos, state, null);

        // A single common state (especially air) spans most local positions. Keep those
        // nearby positions in distinct slots. A collision or a concurrent write only costs a miss.
        int slot = (index ^ System.identityHashCode(state)) & (SLOTS - 1);
        var table = records;
        if (table == null) table = create();
        var hit = table.get(slot);
        if (hit != null && hit.pos() == pos && hit.state() == state) return hit;
        var fresh = new StructureBlockInfo(pos, state, null);
        table.set(slot, fresh);
        return fresh;
    }

    private static synchronized AtomicReferenceArray<StructureBlockInfo> create() {
        if (records == null) records = new AtomicReferenceArray<>(SLOTS);
        return records;
    }

    static synchronized void clearBlocks() {
        records = null;
    }
}
