package com.cybersicilian.exile_core.budget;

import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.BlockPos;

/** Only original immutable template-local positions are shared. Keep arbitrary world coordinates out. */
public final class TemplatePositions {
    private static final int EDGE = 48, HEIGHT = 32;
    private static final AtomicReferenceArray<BlockPos> positions = new AtomicReferenceArray<>(EDGE * EDGE * HEIGHT);

    private TemplatePositions() {}

    public static BlockPos get(int x, int y, int z) {
        if ((x | y | z) < 0 || x >= EDGE || z >= EDGE || y >= HEIGHT) return new BlockPos(x, y, z);
        int index = (y * EDGE + z) * EDGE + x;
        BlockPos hit = positions.get(index);
        if (hit != null) return hit;
        BlockPos fresh = new BlockPos(x, y, z);
        BlockPos before = positions.compareAndExchange(index, null, fresh);
        return before == null ? fresh : before;
    }
}
