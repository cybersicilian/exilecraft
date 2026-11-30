package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.data.ExileXp;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Whether a player's bodily needs are off: calories and starving, continence and the whiteout's chill stop, and the
 * skill-XP multiplier takes the home alone with no calorie gate (#669). Every need's tick asks {@link #off}. A mod
 * that frees its players from the body installs a predicate here (Goety's lich: compat/goety/GoetyLich); core code
 * never names the mod. Once a second the answer is copied onto {@code PlayerData}, which has no player to ask.
 */
public final class Needs {
    private static Predicate<ServerPlayer> exempt = p -> false;

    private Needs() {}

    /** Adds a reason a player has no bodily needs. */
    public static void exempt(Predicate<ServerPlayer> reason) { exempt = exempt.or(reason); }

    /** True while this player has no bodily needs. */
    public static boolean off(ServerPlayer player) { return exempt.test(player); }

    /** Called once from Exile Core's constructor. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) ExileXp.of(p).setNeedsOff(off(p));
        });
    }
}
