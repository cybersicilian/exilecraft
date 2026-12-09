package com.cybersicilian.exile_core.compat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;

/**
 * What counts as wearing engineer's goggles, so Create's overlay reads machines for the wearer. Create only takes
 * predicates on its own goggles item, so mods that can't name Create (Exile Tinkers' goggles modifier, #2503) add theirs
 * here and {@link CreateCompat} hands Create one predicate that asks them all. Without Create nobody asks.
 */
public final class GoggleSight {
    private static final List<Predicate<Player>> SIGHTS = new CopyOnWriteArrayList<>();

    private GoggleSight() {}

    /** {@code sight} says whether a player sees as through goggles. */
    public static void add(Predicate<Player> sight) {
        SIGHTS.add(sight);
    }

    /** Whether anything added says {@code player} sees as through goggles. */
    public static boolean sees(Player player) {
        for (Predicate<Player> s : SIGHTS) {
            if (s.test(player)) return true;
        }
        return false;
    }
}
