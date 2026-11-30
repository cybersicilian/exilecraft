package com.cybersicilian.exile_core.compat.resonance;

import net.minecraft.world.entity.player.Player;

/**
 * The player's Resonance pool (#284): the one bar the body holds (docs/progression/magic-roots.md, Hold), counted in
 * whole R. The bar itself is Iron's Spells' mana, so this names no mod: an adapter installs the {@link Body} when its
 * mod is loaded (compat/irons/IronsResonance on the server, the Iron's client adapter for the local player), and
 * without one the pool is empty with no capacity. Spenders (Exile Tinkers' XP bridge, #142) and the Ledger read and
 * change Resonance only through here.
 */
public final class ResonancePool {
    /** Where the bar lives for one side. Amounts are R; {@link #set} is clamped by the caller to the capacity. */
    public interface Body {
        float amount(Player player);

        float capacity(Player player);

        void set(Player player, float amount);
    }

    /** No magic mod: nothing to hold. */
    public static final Body NONE = new Body() {
        @Override public float amount(Player player) { return 0f; }

        @Override public float capacity(Player player) { return 0f; }

        @Override public void set(Player player, float amount) {}
    };

    private static volatile Body server = NONE;
    private static volatile Body client = NONE;

    private ResonancePool() {}

    /** Called by the adapter of the mod that holds the bar. */
    public static void install(Body serverSide) { server = serverSide; }

    /** The server's body now, so a GameTest that installs its own can put this one back. */
    public static Body installed() { return server; }

    /** Called by the client adapter: reads the local player's synced bar (read-only there). */
    public static void installClient(Body clientSide) { client = clientSide; }

    private static Body body(Player player) { return player.level().isClientSide() ? client : server; }

    /** Whole R held now. */
    public static int amount(Player player) { return (int) Math.floor(body(player).amount(player)); }

    /** Whole R the body can hold. */
    public static int capacity(Player player) { return (int) Math.floor(body(player).capacity(player)); }

    /** Takes {@code r} if the body holds that much; false (and nothing taken) otherwise. Server only. */
    public static boolean spend(Player player, int r) {
        if (r < 0 || player.level().isClientSide()) return false;
        float have = server.amount(player);
        if (have < r) return false;
        server.set(player, have - r);
        return true;
    }

    /** Adds up to {@code r}, never past capacity; returns what went in. Server only. */
    public static int add(Player player, int r) {
        if (r <= 0 || player.level().isClientSide()) return 0;
        float have = server.amount(player);
        float room = Math.max(0f, server.capacity(player) - have);
        int in = (int) Math.min(r, Math.floor(room));
        if (in > 0) server.set(player, have + in);
        return in;
    }
}
