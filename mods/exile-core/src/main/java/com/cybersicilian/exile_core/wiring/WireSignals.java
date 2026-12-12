package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * Signal wiring's one rule (#3382, slice 1 of #2498; design document, "Wiring instead of redstone"): a colour's network
 * is on while any trigger on it is on. A trigger is any redstone source beside a signal tile that is not itself a wire
 * tile (a lever, a button, a pressure plate, a block a lever powers), read on a side whose mode takes in
 * ({@link WireMode#extracts}). While on, every tile of the network gives redstone 15 out of its sides that give out
 * ({@link WireBundleBlockEntity#signalOut}), so doors, pistons, lamps and Create's readers respond unchanged: redstone
 * is the hidden carrier. A signal tile beside an energy wire is that wire's breaker, as any redstone is.
 *
 * <p>A network is walked once ({@link WireGrid#walk}) and kept until a wire on it or beside it changes; a trigger
 * flipping only re-reads the triggers along the kept walk. Lit tiles tell their neighbours, and wire tiles ignore
 * updates from other wire tiles, so a flip costs one pass over the network.
 */
public final class WireSignals {
    private WireSignals() {}

    /** Settles every colour on the signal tile at {@code pos}: on if a trigger anywhere on its network is on. */
    public static void update(Level level, BlockPos pos) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof WireBundleBlockEntity be) || !be.isSignal()) return;
        for (WireColour c : WireColour.values()) if (be.has(c)) settle(level, be, c);
    }

    /**
     * A signal tile at {@code pos} changed its colours, links or modes: settle it and the signal tiles beside it, whose
     * networks it may have joined or split.
     */
    static void around(Level level, BlockPos pos) {
        update(level, pos);
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.isLoaded(n)) update(level, n);
        }
    }

    private static void settle(Level level, WireBundleBlockEntity from, WireColour c) {
        WireGrid.Net net = from.signalNets[c.ordinal()];
        if (net == null || net.stale()) from.signalNets[c.ordinal()] = net = WireGrid.walk(level, from.getBlockPos(), c);
        long[] tiles = net.tiles();
        boolean on = false;
        for (long t : tiles) {
            if (level.getBlockEntity(BlockPos.of(t)) instanceof WireBundleBlockEntity be && be.isSignal() && triggered(level, be, c)) {
                on = true;
                break;
            }
        }
        java.util.List<BlockPos> flipped = new java.util.ArrayList<>();
        for (long t : tiles) {
            BlockPos p = BlockPos.of(t);
            if (level.getBlockEntity(p) instanceof WireBundleBlockEntity be && be.isSignal() && be.has(c) && be.setLit(c, on)) {
                level.updateNeighborsAt(p, be.getBlockState().getBlock());
                flipped.add(p);
            }
        }
        // actuated blocks beside the flipped tiles step aside or come back (#3388), after the whole network has flipped
        if (level instanceof net.minecraft.server.level.ServerLevel sl) for (BlockPos p : flipped) Actuators.around(sl, p);
    }

    /** Whether a trigger beside {@code be} is on, on a side where colour {@code c} takes signals in. */
    static boolean triggered(Level level, WireBundleBlockEntity be, WireColour c) {
        BlockPos p = be.getBlockPos();
        for (Direction d : Direction.values()) {
            if (!be.mode(c, d).extracts()) continue;
            BlockPos n = p.relative(d);
            if (!level.isLoaded(n) || level.getBlockEntity(n) instanceof WireBundleBlockEntity) continue;
            if (level.getSignal(n, d) > 0) return true;
        }
        return false;
    }
}
