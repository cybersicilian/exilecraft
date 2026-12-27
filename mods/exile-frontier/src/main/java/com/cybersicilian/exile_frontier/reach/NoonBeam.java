package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.power.beam.BeamOptics;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One collector, one budget, one receipt per destination. A mirror can direct its share around corners.
 * A reader returns null for unloaded terrain. It never needs to search for a receiver beyond a solid obstruction.
 */
final class NoonBeam {
    static final int RANGE = 16;
    enum Stop { SENT, SHADE, UNLOADED, RANGE, LOOP, BLOCKED, IDLE }
    record Pulse(int sent, Stop stop, BlockPos at) {}
    private BlockPos last;
    private final BlockPos source;
    private final Function<BlockPos, BlockState> read;
    private final Receiver receiver;
    private record Port(BlockPos at, Direction face) {}
    private final Set<Port> tried = new HashSet<>();
    private final Set<BlockPos> served = new HashSet<>();
    private int left = LongNoonRule.NOON_BEAM_FE;

    @FunctionalInterface
    interface Receiver {
        int receive(BlockPos at, Direction face, int offered);
    }

    private NoonBeam(BlockPos source, Function<BlockPos, BlockState> read, Receiver receiver) {
        this.source = source.immutable();
        this.read = read;
        this.receiver = receiver;
    }

    static int route(BlockPos source, Function<BlockPos, BlockState> read, Receiver receiver) {
        return trace(source, read, receiver).sent();
    }

    /** One traversal. Observing a receipt cannot cause a second delivery or simulate a machine write. */
    static Pulse trace(BlockPos source, Function<BlockPos, BlockState> read, Receiver receiver) {
        BlockState start = read.apply(source);
        if (start == null || !LongNoonRule.isMirror(start)) return new Pulse(0, Stop.UNLOADED, source);
        NoonBeam pulse = new NoonBeam(source, read, receiver);
        if (start.is(BeamOptics.MIRRORS)) {
            Direction face = BeamOptics.face(start);
            return face == null ? new Pulse(0, Stop.BLOCKED, source) : pulse.ray(face);
        } else {
            // Keep the original priority of local machines over longer horizontal runs.
            for (Direction dir : Direction.values()) {
                if (pulse.left == 0) break;
                BlockPos neighbour = source.relative(dir);
                BlockState state = read.apply(neighbour);
                if (state != null && !passes(state) && !state.is(BeamOptics.MIRRORS)) {
                    pulse.offer(neighbour, dir.getOpposite());
                }
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (pulse.left == 0) break;
                pulse.ray(dir);
            }
        }
        // An undirected collector may have many dark faces. Never blame an arbitrary final ray.
        return pulse.result(Stop.IDLE, source);
    }

    private Pulse result(Stop reason, BlockPos at) {
        return last == null ? new Pulse(0, reason, at)
                : new Pulse(LongNoonRule.NOON_BEAM_FE - left, Stop.SENT, last);
    }

    private static boolean passes(BlockState state) {
        return state.isAir() || state.is(BeamOptics.WINDOWS) || state.getBlock() instanceof LiquidBlock;
    }

    private void offer(BlockPos at, Direction face) {
        if (served.contains(at) || !tried.add(new Port(at, face))) return;
        int received = Math.clamp(receiver.receive(at, face, left), 0, left);
        if (received > 0) {
            served.add(at);
            left -= received;
            last = at.immutable();
        }
    }

    private Pulse ray(Direction dir) {
        BlockPos at = source;
        Set<BlockPos> turns = new HashSet<>();
        for (int step = 0; step < RANGE; step++) {
            at = at.relative(dir);
            if (at.equals(source)) return result(Stop.LOOP, at);
            BlockState state = read.apply(at);
            if (state == null) return result(Stop.UNLOADED, at);
            if (state.is(BeamOptics.MIRRORS)) {
                if (!turns.add(at)) return result(Stop.LOOP, at);
                if (turns.size() > LaserPower.MAX_MIRROR_HOPS) return result(Stop.RANGE, at);
                Direction out = BeamOptics.face(state);
                if (out == null) return result(Stop.BLOCKED, at);
                if (out == dir.getOpposite()) return result(Stop.LOOP, at);
                dir = out;
                step = -1;
            } else if (!passes(state)) {
                offer(at, dir.getOpposite());
                return result(Stop.BLOCKED, at);
            }
        }
        return result(Stop.RANGE, at);
    }
}
