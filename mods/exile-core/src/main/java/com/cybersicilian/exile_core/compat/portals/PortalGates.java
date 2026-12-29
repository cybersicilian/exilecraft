package com.cybersicilian.exile_core.compat.portals;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * The server checks a tagged window before showing its destination and again on crossing.
 * Only crossing can send a refusal cue. Public windows have no gate.
 */
public final class PortalGates {
    /** A gate: whether this player may cross. It also tells a refused player why (an action-bar line). */
    @FunctionalInterface
    public interface Gate extends Predicate<ServerPlayer> {
    }

    private record Access(Gate crossing, Predicate<ServerPlayer> preview) {}

    private static final Map<String, Access> GATES = new ConcurrentHashMap<>();

    private PortalGates() {
    }

    /** Sets the gate for portals carrying {@code tag} (replacing any earlier one). */
    public static void gate(String tag, Gate gate) {
        // A legacy crossing callback may have side effects. Require explicit preview permission.
        gate(tag, gate, player -> false);
    }

    public static void gate(String tag, Gate crossing, Predicate<ServerPlayer> preview) {
        GATES.put(tag, new Access(crossing, preview));
    }

    public static boolean gated(@Nullable String tag) {
        return tag != null && GATES.containsKey(tag);
    }

    public static boolean mayPreview(@Nullable String tag, ServerPlayer player) {
        if (tag == null || player.isCreative() || player.isSpectator()) return true;
        Access gate = GATES.get(tag);
        return gate == null || gate.preview().test(player);
    }

    public static boolean allows(@Nullable String tag, ServerPlayer player) {
        if (tag == null || player.isCreative() || player.isSpectator()) return true;
        Access gate = GATES.get(tag);
        return gate == null || gate.crossing().test(player);
    }
}
