package com.cybersicilian.exile_core.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;

/**
 * Reasons the local player may not sprint (a broken leg, an empty stamina well). Read by vanilla's own sprint check
 * ({@code mixin/SprintGateMixin} on {@code LocalPlayer.hasEnoughFoodToStartSprinting}), which both starts and stops a
 * sprint, so a blocked player never sprints for a tick and the sprint flag no longer flips every tick (#80). Riding
 * is exempt, as it is for hunger: the mount runs, not you. The server still clears the flag on its own checks.
 */
public final class SprintGate {
    private static final List<Predicate<LocalPlayer>> BLOCKS = new CopyOnWriteArrayList<>();

    private SprintGate() {}

    /** Adds a reason; {@code blocks} returns true while it forbids sprinting. */
    public static void add(Predicate<LocalPlayer> blocks) { BLOCKS.add(blocks); }

    public static boolean blocked(LocalPlayer player) {
        if (player.isPassenger()) return false;
        for (Predicate<LocalPlayer> b : BLOCKS) if (b.test(player)) return true;
        return false;
    }
}
