package com.cybersicilian.exile_frontier.boss.tyrant;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Spire Forest's pools (docs/bosses/18-arc-tyrant.md § Summon and arena; Ian, 2026-12-13, #3453: the Tyrant's
 * pools are built into the Spire Forest only). The Strikefields hall is the Spire Forest's floor: the Master Switch
 * stands on its plinth and the throne comes down there. Its floor between the wheel's {@link TyrantWheel#POOL_FROM}
 * and {@link TyrantWheel#POOL_TO} is one deep in water for good, but for the spokes' busbars, the causeways, the
 * stands' ground and the islands ({@link TyrantWheel#pool}), and the Lineman's alcove. The wheel itself no longer
 * digs: a Tyrant called onto any other floor finds no water, and its Live Water has nothing to run through there.
 */
public final class SpireForestPools {
    /** Set once the pools are in a world's Strikefields hall (a hall an older world built gets them on its next visit). */
    public static final String FLAG = "reach/strikefields/pools_set";
    /** The Lineman's alcove, north of the plinth: these columns stay dry so his seat and its grates keep their floor. */
    static final int ALCOVE_HALF = 2, ALCOVE_FROM = -9;

    private SpireForestPools() {
    }

    /** Whether the floor cell {@code (dx, dz)} from the hall's centre is under water. */
    public static boolean wet(int dx, int dz) {
        if (Math.abs(dx) <= ALCOVE_HALF && dz <= ALCOVE_FROM) return false;
        return TyrantWheel.pool(dx, dz);
    }

    private static boolean wall(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos);
    }

    /**
     * Floods the pools into the hall floor round {@code center} (the dais's middle block, in the floor) and answers
     * how many cells hold water. A cell is flooded only where the floor is a plain whole block with open air over it
     * and a whole block under it, and only if the pool about it holds its water: any cell with an open side is left
     * dry, and its neighbours after it, until what is left is tight.
     */
    public static int lay(ServerLevel level, BlockPos center) {
        Set<BlockPos> cells = new HashSet<>();
        int reach = (int) TyrantWheel.POOL_TO + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (!wet(dx, dz)) continue;
                BlockPos p = center.offset(dx, 0, dz);
                if (!level.isLoaded(p)) continue;
                BlockState state = level.getBlockState(p);
                if (wall(level, p) && !state.hasBlockEntity() && state.getDestroySpeed(level, p) >= 0.0F
                        && wall(level, p.below()) && level.getBlockState(p.above()).isAir()) cells.add(p.immutable());
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Iterator<BlockPos> it = cells.iterator(); it.hasNext(); ) {
                BlockPos p = it.next();
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos n = p.relative(side);
                    if (cells.contains(n) || wall(level, n)) continue;
                    it.remove();
                    changed = true;
                    break;
                }
            }
        }
        for (BlockPos p : cells) level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
        return cells.size();
    }
}
