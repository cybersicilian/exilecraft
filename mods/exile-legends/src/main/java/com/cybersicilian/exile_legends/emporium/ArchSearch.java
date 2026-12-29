package com.cybersicilian.exile_legends.emporium;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** One shared bearing until the first footprint fits. The search advances as travellers load terrain. */
final class ArchSearch {
    private BlockPos aim;
    private Direction forward;
    private int cursor;

    // Probe the centre first, then fan out either side, in front of the bearer.
    private static final int[] LATERAL = {0, 7, -7, 15, -15, 22, -22, 30, -30};
    private static final int[] DEPTH = {48, 40, 56, 32, 64, 24};

    BlockPos aim() { return aim; }

    /** The first safe site is committed by the caller. No provisional position becomes a portal. */
    BlockPos seek(BlockPos from, Direction facing, Function<BlockPos, BlockPos> site) {
        int distance = aim == null ? 0 : Math.abs(from.getX() - aim.getX()) + Math.abs(from.getZ() - aim.getZ());
        if (distance < 24 || distance > 112) {
            forward = facing;
            aim = from.relative(forward, DEPTH[0]);
            cursor = 0;
        }
        for (int i = 0; i < 9; i++) {
            int pass = cursor / (DEPTH.length * LATERAL.length);
            int n = cursor % (DEPTH.length * LATERAL.length);
            cursor = (cursor + 1) % (64 * DEPTH.length * LATERAL.length);
            BlockPos candidate = aim.relative(forward, DEPTH[n / LATERAL.length] - DEPTH[0] + pass / 8)
                    .relative(forward.getClockWise(), LATERAL[n % LATERAL.length] + pass % 8);
            BlockPos found = site.apply(candidate);
            if (found != null) return found;
        }
        return null;
    }
}
