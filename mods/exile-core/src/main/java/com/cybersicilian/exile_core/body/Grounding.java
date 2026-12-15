package com.cybersicilian.exile_core.body;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;

/**
 * Whether a player is earthed: worn gear that carries current to the ground instead of through them (#3453). Exile
 * Core asks; the mods that own such gear answer by adding a source (Exile Tinkers' Grounding band armour modifier).
 * Read by the Strikefields' sky strikes and by the Arc Tyrant's Live Water and Charged Air
 * (docs/bosses/18-arc-tyrant.md), which never see the gear itself.
 */
public final class Grounding {
    private static final List<Predicate<ServerPlayer>> SOURCES = new CopyOnWriteArrayList<>();

    private Grounding() {
    }

    /** Adds a way to be earthed: {@code worn} is asked for a player whenever current would run through them. */
    public static void source(Predicate<ServerPlayer> worn) {
        SOURCES.add(worn);
    }

    /** Whether anything {@code player} wears earths them. */
    public static boolean grounded(ServerPlayer player) {
        for (Predicate<ServerPlayer> worn : SOURCES) {
            if (worn.test(player)) return true;
        }
        return false;
    }
}
