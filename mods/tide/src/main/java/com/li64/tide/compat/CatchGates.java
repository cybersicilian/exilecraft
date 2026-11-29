package com.li64.tide.compat;

import com.li64.tide.Tide;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;

/**
 * Friendsgiving fork (FORK.md, change 1): lets another mod veto, per player, which fish can bite and which fishing
 * mediums a hook works in. Tide itself knows nothing about who may catch what; a skill mod (the pack's Exile Core)
 * supplies the rule. With no gate registered every fish and medium is allowed, as upstream.
 *
 * <p>Loader-neutral. On NeoForge, mods send gates to {@code tide} over InterModComms during enqueue:
 * <ul>
 *   <li>{@code "fish_gate"}: a {@code BiPredicate<Player, Item>}, whether this player may hook this fish. A vetoed
 *   fish drops out of the bite pool before the weighted pick, so another fish (or loot) bites instead.</li>
 *   <li>{@code "medium_gate"}: a {@code BiPredicate<Player, ResourceLocation>}, whether this player's hook works in a
 *   medium ({@code tide:lava}, {@code tide:void}). Asked once per cast, never per tick.</li>
 *   <li>{@code "luck_bonus"} and {@code "lure_bonus"} (FORK.md, change 4): a {@code ToIntFunction<Player>}, levels of
 *   luck or lure speed the player's hook gets on top of the rod's, asked once at cast.</li>
 * </ul>
 * Only JDK and Minecraft types cross the boundary, so neither mod compiles against the other.
 */
public final class CatchGates {
    public static final String FISH_GATE = "fish_gate";
    public static final String MEDIUM_GATE = "medium_gate";
    public static final String LUCK_BONUS = "luck_bonus";
    public static final String LURE_BONUS = "lure_bonus";

    private static final List<BiPredicate<Player, Item>> FISH = new CopyOnWriteArrayList<>();
    private static final List<BiPredicate<Player, ResourceLocation>> MEDIUM = new CopyOnWriteArrayList<>();
    private static final List<ToIntFunction<Player>> LUCK = new CopyOnWriteArrayList<>();
    private static final List<ToIntFunction<Player>> LURE = new CopyOnWriteArrayList<>();

    private CatchGates() {}

    /** Takes one gate message; unknown methods and wrongly typed values are logged and ignored. */
    @SuppressWarnings("unchecked")
    public static void register(String method, Object gate) {
        if ((method.equals(LUCK_BONUS) || method.equals(LURE_BONUS)) && gate instanceof ToIntFunction<?> bonus) {
            (method.equals(LUCK_BONUS) ? LUCK : LURE).add((ToIntFunction<Player>) bonus);
            return;
        }
        if (!(gate instanceof BiPredicate<?, ?> predicate)) {
            Tide.LOG.warn("Ignoring catch gate '{}': not a BiPredicate ({})", method, gate);
            return;
        }
        switch (method) {
            case FISH_GATE -> FISH.add((BiPredicate<Player, Item>) predicate);
            case MEDIUM_GATE -> MEDIUM.add((BiPredicate<Player, ResourceLocation>) predicate);
            default -> Tide.LOG.warn("Ignoring unknown catch gate '{}'", method);
        }
    }

    /** Whether {@code player} may hook {@code fish}; true with no player (tests, commands) or no gates. */
    public static boolean allowsFish(@Nullable Player player, Item fish) {
        if (player == null) return true;
        for (BiPredicate<Player, Item> gate : FISH) if (!gate.test(player, fish)) return false;
        return true;
    }

    /** Extra luck levels for {@code player}'s hook at cast (FORK.md, change 4); 0 with no bonus registered. */
    public static int luckBonus(Player player) {
        return sum(LUCK, player);
    }

    /** Extra lure-speed levels for {@code player}'s hook at cast (FORK.md, change 4); 0 with no bonus registered. */
    public static int lureBonus(Player player) {
        return sum(LURE, player);
    }

    private static int sum(List<ToIntFunction<Player>> bonuses, Player player) {
        int total = 0;
        for (ToIntFunction<Player> bonus : bonuses) total += bonus.applyAsInt(player);
        return total;
    }

    /** Whether {@code player}'s hook works in {@code medium}; true with no player or no gates. */
    public static boolean allowsMedium(@Nullable Player player, ResourceLocation medium) {
        if (player == null) return true;
        for (BiPredicate<Player, ResourceLocation> gate : MEDIUM) if (!gate.test(player, medium)) return false;
        return true;
    }
}
