package com.cybersicilian.exile_core.lockpick.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;

/** Nearest offsets first, split evenly across one second. Each pass has one fixed centre. */
final class LockSweep {
    private final List<BlockPos> offsets = new ArrayList<>();
    private final int slice;
    private int next;
    private BlockPos centre;

    LockSweep(int radius, int vertical, int ticks) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x * x + z * z > radius * radius) continue;
                for (int y = -vertical; y <= vertical; y++) offsets.add(new BlockPos(x, y, z));
            }
        }
        offsets.sort(Comparator.comparingDouble(p -> p.distSqr(BlockPos.ZERO)));
        slice = Math.ceilDiv(offsets.size(), ticks);
    }

    void reset() { next = 0; }

    boolean starting(BlockPos at) {
        if (next != 0 && centre.distSqr(at) <= 64) return false;
        centre = at.immutable();
        next = 0;
        return true;
    }

    @FunctionalInterface
    interface Visit { void check(BlockPos pos, double distance); }

    void step(Visit visit) {
        var pos = new BlockPos.MutableBlockPos();
        int end = Math.min(offsets.size(), next + slice);
        while (next < end) {
            BlockPos offset = offsets.get(next++);
            pos.setWithOffset(centre, offset);
            visit.check(pos, offset.distSqr(BlockPos.ZERO));
        }
        if (next == offsets.size()) next = 0;
    }
}
