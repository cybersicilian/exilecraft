package io.github.stainlessstasis.manifold.factory_component.machine;

import java.util.Collection;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * How much faster a machine runs for the player who builds or opens it: 0.2 is a 20% faster pace, so each craft takes
 * {@code 1 / 1.2} of the recipe's time. Manifold has no skills of its own; a pack installs the source (the pack's is
 * Exile Core's {@code engineering.machine_speed}, installed by exile-compat), and without one every pace is 0. Read
 * once when a machine is placed and when a player opens it, never per tick.
 *
 * <p>A machine also has a site pace: what stands against its blocks (the pack's machine upgrades, #2408, installed by
 * exile-compat), read when it loads, when a neighbour changes and when it is opened. The two add.
 */
public final class MachinePace {
    private static volatile ToDoubleFunction<ServerPlayer> source = p -> 0;
    private static volatile ToDoubleBiFunction<ServerLevel, Collection<BlockPos>> site = (l, f) -> 0;

    private MachinePace() {}

    /** Installs the source; null puts back "no pace". */
    public static void install(ToDoubleFunction<ServerPlayer> newSource) {
        source = newSource == null ? p -> 0 : newSource;
    }

    /** Installs the site source (what stands against a machine's blocks); null puts back "no site pace". */
    public static void installSite(ToDoubleBiFunction<ServerLevel, Collection<BlockPos>> newSite) {
        site = newSite == null ? (l, f) -> 0 : newSite;
    }

    /** The site pace of a machine occupying {@code footprint}, never below 0. */
    public static double site(ServerLevel level, Collection<BlockPos> footprint) {
        return Math.max(0, site.applyAsDouble(level, footprint));
    }

    /** The player's pace, never below 0. */
    public static double of(ServerPlayer player) {
        return Math.max(0, source.applyAsDouble(player));
    }

    /** A recipe's time at {@code pace}: never under one tick. */
    public static long ticks(long recipeTicks, double pace) {
        return Math.max(1, Math.round(recipeTicks / (1 + Math.max(0, pace))));
    }
}
