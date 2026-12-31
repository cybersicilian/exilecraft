package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * Finds one colour's network: every tile reached through that colour's wire links, and the block connections on it
 * that take energy. Each walk is kept as a {@link Net} until a wire on it or beside it changes ({@link #bump}), so a
 * change in one base no longer makes every source in the world walk its network again (#2261 item 4). Wires change
 * seldom (placing, breaking, a wrench click, a neighbour coming or going, a chunk loading), so a walk is rare.
 */
public final class WireGrid {
    /** Tiles one walk visits at most; a bigger network is cut off there. */
    static final int MAX_TILES = 8192;
    /** Per level: the kept walks each tile position is on. Weak, so an unloaded level's walks go with it. */
    private static final Map<Level, Long2ObjectOpenHashMap<List<Net>>> MEMBERS = new WeakHashMap<>();

    private WireGrid() {}

    /** A block connection on the network: the wire tile and the side its block is on. */
    public record End(BlockPos wire, Direction side) {
        BlockPos block() { return wire.relative(side); }
    }

    /** One colour's walk from one tile: the ends that give energy out, good until a wire it touches changes. */
    static final class Net {
        final List<End> inserts, sources;
        private final long[] tiles;
        private boolean stale;
        /** A panel may create a walk before the wire's first electrical sample. */
        boolean settled;

        private Net(List<End> inserts, List<End> sources, long[] tiles) {
            this.inserts = inserts;
            this.sources = sources;
            this.tiles = tiles;
        }

        boolean stale() { return stale; }

        /** The tiles the walk reached, as {@link BlockPos#asLong} values; read only. */
        long[] tiles() { return tiles; }
    }

    /** The wire at {@code at} changed its colours, links or modes, or came or went: walks on it or beside it are stale. */
    static void bump(Level level, BlockPos at) {
        if (level.isClientSide) return;   // walks are server-side only; keeps MEMBERS on one thread
        Long2ObjectOpenHashMap<List<Net>> members = MEMBERS.get(level);
        if (members == null || members.isEmpty()) return;
        long pos = at.asLong();
        staleAt(members, pos);
        for (Direction d : Direction.values()) staleAt(members, BlockPos.offset(pos, d));
    }

    private static void staleAt(Long2ObjectOpenHashMap<List<Net>> members, long pos) {
        List<Net> nets = members.get(pos);
        if (nets == null) return;
        for (Net n : List.copyOf(nets)) {
            n.stale = true;
            for (long t : n.tiles) {
                List<Net> on = members.get(t);
                if (on != null && on.remove(n) && on.isEmpty()) members.remove(t);
            }
        }
    }

    /** No matching wire is disconnected. Multiple input colours conflict at this face.
     * Share one topology across charge meters, instruments and all their consumers. */
    record Receive(Net net,WireColour colour) {}
    static Receive receive(Level level,BlockPos at,Direction outward) {
        return receive(level,at,outward,null);
    }

    /** An explicit selector subscribes to one colour. An unselected receiver rejects ambiguous input. */
    static Receive receive(Level level,BlockPos at,Direction outward,WireColour wanted) {
        var wire=at.relative(outward);
        if (level.isClientSide || !level.isLoaded(wire)
                || !(level.getBlockEntity(wire) instanceof WireBundleBlockEntity be) || !be.isSignal()) return null;
        WireColour colour=null;
        for (var c:WireColour.values()) if ((wanted==null || c==wanted) && be.has(c) && be.mode(c,outward.getOpposite()).inserts()) {
            if (colour!=null) return new Receive(null,null);
            colour=c;
        }
        if (colour==null) return null;
        return new Receive(signal(level,be,colour),colour);
    }

    /** Walks colour {@code c}'s network through {@code from} and keeps the walk until a tile on it changes. */
    static Net walk(Level level, BlockPos from, WireColour c) {
        List<End> out = new ArrayList<>(), sources = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        todo.add(from);
        seen.add(from);
        while (!todo.isEmpty() && seen.size() <= MAX_TILES) {
            BlockPos p = todo.poll();
            if (!(level.getBlockEntity(p) instanceof WireBundleBlockEntity be)) continue;
            BlockPos remote = Substations.peer(level, be, c);
            if (remote != null && seen.add(remote)) todo.add(remote);
            WireLook look = be.look();
            for (Direction d : Direction.values()) {
                if (be.isSignal() && look.toBlock(c, d) && be.mode(c, d).extracts()) sources.add(new End(p, d));
                if (look.toBlock(c, d) && be.mode(c, d).inserts()) out.add(new End(p, d));
                BlockPos n = p.relative(d);
                if (be.isSignal()) {
                    // A cached arm can predate a chunk load or a change at the opposite socket.
                    if (be.mode(c, d) != WireMode.OFF && !seen.contains(n) && level.isLoaded(n)
                            && level.getBlockEntity(n) instanceof WireBundleBlockEntity other
                            && !other.isRemoved() && other.isSignal() && other.has(c)
                            && other.mode(c, d.getOpposite()) != WireMode.OFF && seen.add(n)) todo.add(n);
                } else if (look.toWire(c, d) && level.isLoaded(n) && seen.add(n)) todo.add(n);
            }
        }
        long[] tiles = new long[seen.size()];
        int i = 0;
        for (BlockPos p : seen) tiles[i++] = p.asLong();
        Net net = new Net(List.copyOf(out), List.copyOf(sources), tiles);
        Long2ObjectOpenHashMap<List<Net>> members = MEMBERS.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        for (long t : tiles) {
            List<Net> on = members.get(t);
            if (on == null) members.put(t, on = new ArrayList<>(1));
            on.add(net);
        }
        return net;
    }

    /** One shared signal walk. Consumers check their own endpoint direction and limits. */
    static Net signal(Level level, WireBundleBlockEntity be, WireColour colour) {
        var net=be.signalNets[colour.ordinal()];
        if (net==null || net.stale()) {
            net=walk(level,be.getBlockPos(),colour);
            for (long cell:net.tiles()) {
                var pos=BlockPos.of(cell);
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof WireBundleBlockEntity tile
                        && tile.isSignal() && tile.has(colour)) tile.signalNets[colour.ordinal()]=net;
            }
        }
        return net;
    }
}
