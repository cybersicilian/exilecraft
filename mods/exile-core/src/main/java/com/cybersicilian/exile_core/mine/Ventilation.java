package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile_core.compat.movement.FanUpdrafts;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Whether air moves at a working face (#321): a walk through the open blocks from the face, at most
 * {@code vent_reach} of them, that finds the open sky or a turning fan ({@link DeepMine#FANS}: Create's encased fans
 * and their kin; a stopped one moves no air, {@link FanUpdrafts#stilled}). It runs only when a block is mined or a
 * flame is set underground, so nothing ticks. A shaft longer than the reach counts as still air, as a dead-end drift
 * does: that is what the fans are for.
 */
public final class Ventilation {
    private Ventilation() {}

    public static boolean ventilated(Level level, BlockPos face, int reach) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        open.add(face.immutable());
        seen.add(face.immutable());
        while (!open.isEmpty() && seen.size() <= reach) {
            BlockPos at = open.poll();
            if (level.canSeeSky(at)) return true;
            for (Direction d : Direction.values()) {
                BlockPos next = at.relative(d);
                if (seen.contains(next) || !level.isLoaded(next)) continue;
                BlockState s = level.getBlockState(next);
                if (s.is(DeepMine.FANS)) {
                    if (!FanUpdrafts.stilled(level, next)) return true;
                    continue;
                }
                if (!passable(level, next, s)) continue;
                seen.add(next);
                open.add(next);
            }
        }
        return false;
    }

    /** Air moves through what has no collision and holds no liquid: open blocks, torches, rails, ladders. */
    static boolean passable(Level level, BlockPos pos, BlockState s) {
        return s.getFluidState().isEmpty() && s.getCollisionShape(level, pos).isEmpty();
    }
}
