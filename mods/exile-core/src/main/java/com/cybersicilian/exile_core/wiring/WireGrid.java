package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * Finds one colour's network: every tile reached through that colour's wire links, and the block connections on it
 * that take energy. Each tile caches its answer until any wire anywhere changes ({@link #bump}); wires change seldom
 * (placing, breaking, a wrench click, a neighbour coming or going), so a walk is rare.
 */
public final class WireGrid {
    /** Tiles one walk visits at most; a bigger network is cut off there. */
    static final int MAX_TILES = 8192;
    private static int version;

    private WireGrid() {}

    /** A block connection on the network: the wire tile and the side its block is on. */
    public record End(BlockPos wire, Direction side) {
        BlockPos block() { return wire.relative(side); }
    }

    /** Some wire's colours, links or modes changed: every cached network is stale. */
    static void bump() { version++; }

    static int version() { return version; }

    /** The connections of colour {@code c}'s network through {@code from} that give energy to their block. */
    static List<End> inserts(Level level, BlockPos from, WireColour c) {
        List<End> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        todo.add(from);
        seen.add(from);
        while (!todo.isEmpty() && seen.size() <= MAX_TILES) {
            BlockPos p = todo.poll();
            if (!(level.getBlockEntity(p) instanceof WireBundleBlockEntity be)) continue;
            WireLook look = be.look();
            for (Direction d : Direction.values()) {
                if (look.toBlock(c, d) && be.mode(c, d).inserts()) out.add(new End(p, d));
                BlockPos n = p.relative(d);
                if (look.toWire(c, d) && level.isLoaded(n) && seen.add(n)) todo.add(n);
            }
        }
        return List.copyOf(out);
    }
}
