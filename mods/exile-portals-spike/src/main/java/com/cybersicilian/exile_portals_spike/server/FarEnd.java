package com.cybersicilian.exile_portals_spike.server;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * Picks the far end: the roof of an open cave near (x, z), so looking down the hole shows the cave from its ceiling
 * (the Descent's shaft, carved through the roof rock). Falls back to carving a room when no cave is found.
 */
final class FarEnd {
    private FarEnd() {}

    static BlockPos find(ServerLevel far, int x, int z) {
        int top = Math.min(far.getMaxBuildHeight() - 8, 200), bottom = far.getMinBuildHeight() + 8;
        for (int r = 0; r <= 48; r += 4) {
            for (int dx = -r; dx <= r; dx += 4) {
                for (int dz = -r; dz <= r; dz += 4) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int y = roofOverCave(far, x + dx, z + dz, top, bottom);
                    if (y != Integer.MIN_VALUE) return new BlockPos(x + dx, y, z + dz);
                }
            }
        }
        ExilePortalsSpike.LOG.warn("portalspike: no open cave near {}, {}; carving a room", x, z);
        for (BlockPos p : BlockPos.betweenClosed(x - 8, 40, z - 8, x + 8, 63, z + 8)) far.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        return new BlockPos(x, 64, z);
    }

    /** The y of a solid roof's underside with 5x5 open air at least 16 deep below it, scanning down; MIN_VALUE if none. */
    private static int roofOverCave(ServerLevel far, int x, int z, int top, int bottom) {
        boolean solidAbove = false;
        for (int y = top; y > bottom + 16; y--) {
            boolean open = clear(far, x, y, z);
            if (open && solidAbove) {
                boolean deep = true;
                for (int d = 1; d < 16 && deep; d++) deep = clear(far, x, y - d, z);
                if (deep) return y + 1;
            }
            solidAbove = !open;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean clear(ServerLevel far, int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (!far.getBlockState(new BlockPos(x + dx, y, z + dz)).isAir()) return false;
            }
        }
        return true;
    }
}
