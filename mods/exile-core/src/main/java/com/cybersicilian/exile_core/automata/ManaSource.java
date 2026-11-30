package com.cybersicilian.exile_core.automata;

import net.minecraft.server.level.ServerPlayer;

/**
 * Where winding a cell takes its R from: the player's one mana bar (magic-roots: Hold, the body). Iron's Spells owns
 * that bar; {@code compat.irons.IronsMana} installs itself when Iron's is loaded. Without it, cells can still be filled
 * in a mana pool.
 */
public interface ManaSource {
    /** Takes up to {@code wanted} whole R from the player's mana; returns how much it took. */
    int draw(ServerPlayer player, int wanted);

    ManaSource NONE = (p, w) -> 0;

    static ManaSource active() { return Holder.active; }

    static void install(ManaSource s) { Holder.active = s == null ? NONE : s; }

    final class Holder {
        private static volatile ManaSource active = NONE;

        private Holder() {}
    }
}
