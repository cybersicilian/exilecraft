package com.cybersicilian.exile_core.budget;

import java.lang.ref.SoftReference;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Share immutable local positions and untagged block records only during template decoding. */
public final class TemplatePositions {
    private static final int EDGE = 48, HEIGHT = 32, COUNT = EDGE * EDGE * HEIGHT;
    // An expiry sweep can run even when the client optimization is disabled.
    private static final class Coordinates {
        static final AtomicReferenceArray<BlockPos> TABLE = new AtomicReferenceArray<>(COUNT);
    }

    // Keep the first state at each common position out of the collision table.
    private static final int SLOTS = 1 << 16;
    private static volatile AtomicReferenceArray<StructureBlockInfo> primary, alternatives;

    // Outside the common range, use the last record itself as the position index.
    // Only allocate occupied 8x8x8 pages. GC can discard them before the next sweep.
    private static final int LIMIT = 96, PAGES = LIMIT / 8;
    private static volatile SoftReference<Region> recent = new SoftReference<>(null);

    private static final class Region {
        private final AtomicReferenceArray<AtomicReferenceArray<StructureBlockInfo>> pages =
                new AtomicReferenceArray<>(PAGES * PAGES * PAGES);

        AtomicReferenceArray<StructureBlockInfo> page(int x, int y, int z, boolean create) {
            int index = ((y >> 3) * PAGES + (z >> 3)) * PAGES + (x >> 3);
            var page = pages.get(index);
            if (page != null || !create) return page;
            var fresh = new AtomicReferenceArray<StructureBlockInfo>(512);
            var before = pages.compareAndExchange(index, null, fresh);
            return before == null ? fresh : before;
        }
    }

    private TemplatePositions() {}

    private static int index(int x, int y, int z) {
        if ((x | y | z) < 0 || x >= EDGE || z >= EDGE || y >= HEIGHT) return -1;
        return (y * EDGE + z) * EDGE + x;
    }

    private static int offset(int x, int y, int z) {
        return ((y & 7) << 6) | ((z & 7) << 3) | (x & 7);
    }

    private static AtomicReferenceArray<StructureBlockInfo> outer(int x, int y, int z, boolean create) {
        if ((x | y | z) < 0 || x >= LIMIT || y >= LIMIT || z >= LIMIT) return null;
        var region = recent.get();
        if (region == null) {
            if (!create) return null;
            region = createRegion();
        }
        return region.page(x, y, z, create);
    }

    public static BlockPos get(int x, int y, int z) {
        int index = index(x, y, z);
        if (index < 0) {
            var page = outer(x, y, z, false);
            var hit = page == null ? null : page.get(offset(x, y, z));
            return hit == null ? new BlockPos(x, y, z) : hit.pos();
        }
        var positions = Coordinates.TABLE;
        BlockPos hit = positions.get(index);
        if (hit != null) return hit;
        BlockPos fresh = new BlockPos(x, y, z);
        BlockPos before = positions.compareAndExchange(index, null, fresh);
        return before == null ? fresh : before;
    }

    /** Never retain block entity data or mutable positions. A race only costs a cache miss. */
    public static StructureBlockInfo block(BlockPos pos, BlockState state, CompoundTag tag) {
        if (tag != null || state == null || pos == null || pos.getClass() != BlockPos.class)
            return new StructureBlockInfo(pos, state, tag);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        int slot = index(x, y, z);
        if (slot < 0) {
            var page = outer(x, y, z, true);
            if (page == null) return new StructureBlockInfo(pos, state, null);
            return reuse(page, offset(x, y, z), pos, state);
        }

        var table = primary;
        if (table == null) table = createPrimary();
        var hit = table.get(slot);
        if (hit == null) return store(table, slot, pos, state);
        if (hit.pos() == pos && hit.state() == state) return hit;

        table = alternatives;
        if (table == null) table = createAlternatives();
        return reuse(table, (slot ^ System.identityHashCode(state)) & (SLOTS - 1), pos, state);
    }

    private static StructureBlockInfo reuse(AtomicReferenceArray<StructureBlockInfo> table,
            int slot, BlockPos pos, BlockState state) {
        var hit = table.get(slot);
        if (hit != null && hit.pos() == pos && hit.state() == state) return hit;
        return store(table, slot, pos, state);
    }

    private static StructureBlockInfo store(AtomicReferenceArray<StructureBlockInfo> table,
            int slot, BlockPos pos, BlockState state) {
        var fresh = new StructureBlockInfo(pos, state, null);
        table.setRelease(slot, fresh);
        return fresh;
    }

    private static synchronized AtomicReferenceArray<StructureBlockInfo> createPrimary() {
        if (primary == null) primary = new AtomicReferenceArray<>(COUNT);
        return primary;
    }

    private static synchronized AtomicReferenceArray<StructureBlockInfo> createAlternatives() {
        if (alternatives == null) alternatives = new AtomicReferenceArray<>(SLOTS);
        return alternatives;
    }

    private static synchronized Region createRegion() {
        var region = recent.get();
        if (region == null) {
            region = new Region();
            recent = new SoftReference<>(region);
        }
        return region;
    }

    static synchronized void clearBlocks() {
        primary = alternatives = null;
        recent.clear();
    }
}
