package com.hbm.ntm.rbmk;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * The reactors running in each level, by console cell (server thread only). A reactor is opened by whoever forms it and
 * closed when it unforms or melts; one whose console stopped ticking (its chunk unloaded) drops out of {@link #near}
 * and is opened afresh from its saved controls when it ticks again.
 */
public final class RbmkReactors {
    /** A reactor that hasn't ticked for this long is not running. */
    static final long STALE = 40;

    private static final Map<ServerLevel, Map<BlockPos, RbmkReactor>> BY_LEVEL = new WeakHashMap<>();

    private RbmkReactors() {}

    private static Map<BlockPos, RbmkReactor> of(ServerLevel level) { return BY_LEVEL.computeIfAbsent(level, l -> new HashMap<>()); }

    /** The reactor at {@code console}, if one is open. */
    public static Optional<RbmkReactor> get(ServerLevel level, BlockPos console) { return Optional.ofNullable(of(level).get(console)); }

    /**
     * The reactor at {@code console}, opened over {@code columnCells} with {@code saved} controls if none is open, or
     * if the open one covers other cells (the reactor re-formed at another size).
     */
    public static RbmkReactor open(ServerLevel level, BlockPos console, Collection<BlockPos> columnCells, CompoundTag saved) {
        RbmkReactor r = of(level).get(console);
        if (r != null && r.cellCount() == columnCells.size() && !r.melted() && level.getGameTime() - r.lastTick <= STALE) return r;
        r = new RbmkReactor(level, console, columnCells, saved);
        of(level).put(console.immutable(), r);
        return r;
    }

    /** Manual hatch actions belong to the reactor owning that exact kept column. */
    static Optional<RbmkReactor> owner(ServerLevel level, ColumnBlockEntity column) {
        if (column.isRemoved()) return Optional.empty();
        for (var r : of(level).values()) {
            if (r.melted() || level.getGameTime() - r.lastTick > STALE) continue;
            int i = r.index(column.getBlockPos());
            if (i >= 0 && i < r.columns().length && r.columns()[i] == column) return Optional.of(r);
        }
        return Optional.empty();
    }

    /** Forgets the reactor at {@code console} (unformed or melted). */
    public static void close(ServerLevel level, BlockPos console) { of(level).remove(console); }

    /** The running reactor whose console is nearest {@code pos}, within {@code radius} blocks. */
    public static Optional<RbmkReactor> near(ServerLevel level, BlockPos pos, int radius) {
        long now = level.getGameTime();
        // An exact console lookup shares the same freshness and safety checks as a radius search.
        if (radius == 0)
            return get(level, pos).filter(r -> pos.equals(r.console()) && !r.melted() && now - r.lastTick <= STALE);
        RbmkReactor best = null;
        double bestD = (double) radius * radius;
        for (RbmkReactor r : of(level).values()) {
            if (r.melted() || now - r.lastTick > STALE) continue;
            double d = r.console().distSqr(pos);
            if (d <= bestD) {
                best = r;
                bestD = d;
            }
        }
        return Optional.ofNullable(best);
    }
}
