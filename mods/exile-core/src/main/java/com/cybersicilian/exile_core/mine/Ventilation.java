package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile_core.compat.movement.FanUpdrafts;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.function.Predicate;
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
    private static final Direction[] SIDES = Direction.values();

    private Ventilation() {}

    public static boolean ventilated(Level level, BlockPos face, int reach) {
        return walk(face, reach, level::canSeeSky, (pos, room) -> {
            if (!level.isLoaded(pos)) return Cell.WALL;
            BlockState s = level.getBlockState(pos);
            if (s.is(DeepMine.FANS)) return FanUpdrafts.stilled(level, pos) ? Cell.WALL : Cell.FAN;
            return room && passable(level, pos, s) ? Cell.AIR : Cell.WALL;
        });
    }

    enum Cell { WALL, AIR, FAN }

    /** The position is scratch space. Read it synchronously, without retaining it. */
    interface Probe { Cell read(BlockPos pos, boolean room); }

    static boolean walk(BlockPos face, int reach, Predicate<BlockPos> sky, Probe probe) {
        if (sky.test(face)) return true;
        // Cache probes for this walk only. Doors, moving fans and asynchronous sky light
        // can change between cuts even when no block was replaced.
        var tested = new LongOpenHashSet();
        var open = new ArrayList<BlockPos>();
        open.add(face.immutable());
        tested.add(face.asLong());
        var next = new BlockPos.MutableBlockPos();
        for (int i = 0; i < open.size(); i++) {
            BlockPos at = open.get(i);
            if (i != 0 && sky.test(at)) return true;
            for (Direction d : SIDES) {
                next.setWithOffset(at, d);
                if (!tested.add(next.asLong())) continue;
                // Only passable cells count toward reach. Fans at the boundary still count.
                boolean room = open.size() < reach;
                Cell cell = probe.read(next, room);
                if (cell == Cell.FAN) return true;
                if (room && cell == Cell.AIR) open.add(next.immutable());
            }
        }
        return false;
    }

    /** Air moves through what has no collision and holds no liquid: open blocks, torches, rails, ladders. */
    static boolean passable(Level level, BlockPos pos, BlockState s) {
        return s.getFluidState().isEmpty() && s.getCollisionShape(level, pos).isEmpty();
    }
}
