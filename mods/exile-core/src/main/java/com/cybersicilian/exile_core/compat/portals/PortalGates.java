package com.cybersicilian.exile_core.compat.portals;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Who may cross a tagged see-through portal. A portal mod's bridge asks {@link #allows} on the server before it lets a
 * player through (none is installed today, see {@link SeeThroughPortals}). A refused player stays on this side, so a gate keeps
 * a lock the old portal block had (the Twilight Forest's "unworthy" check). Ungated tags let everyone through.
 */
public final class PortalGates {
    /** A gate: whether this player may cross. It also tells a refused player why (an action-bar line). */
    @FunctionalInterface
    public interface Gate extends Predicate<ServerPlayer> {
    }

    private static final Map<String, Gate> GATES = new ConcurrentHashMap<>();

    private PortalGates() {
    }

    /** Sets the gate for portals carrying {@code tag} (replacing any earlier one). */
    public static void gate(String tag, Gate gate) {
        GATES.put(tag, gate);
    }

    public static boolean allows(@Nullable String tag, ServerPlayer player) {
        if (tag == null || player.isCreative() || player.isSpectator()) return true;
        Gate gate = GATES.get(tag);
        return gate == null || gate.test(player);
    }
}
