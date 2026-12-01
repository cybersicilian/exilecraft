package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.hints.ExileHints;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Lived-through events: a blood moon, a storm night, anything with a start and an end that a player can die in. A
 * player is a witness from the first check that finds the ordeal underway for them, and fires
 * {@value #TRIGGER} (subject: the ordeal's id) at the first check that finds it over, unless they died, logged out or
 * changed dimension in between. Each ordeal is one test, {@code underway(player)}, polled every two seconds, so the
 * ordeal can be world-wide (a lunar event) or local (the storm over one player's head). Witnesses live in memory: a
 * server restart in the middle of one forgets it, which costs a node at most one more night.
 */
public final class Ordeals {
    public static final String TRIGGER = "exile_core:event_survived";
    static final int EVERY = 40;

    private static final Map<String, BiPredicate<ServerPlayer, Boolean>> ORDEALS = new HashMap<>();
    private static final Map<UUID, Set<String>> WITNESSES = new HashMap<>();

    private Ordeals() {}

    /**
     * Adds an ordeal. {@code underway} answers whether it is on for this player now; its second argument says whether
     * they are already a witness, so an ordeal can begin on one condition and end on another (a storm night begins
     * with thunder after dark and ends at dawn, however the storm goes).
     */
    public static void add(String id, BiPredicate<ServerPlayer, Boolean> underway) {
        ORDEALS.put(id, underway);
    }

    static void init() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && (p.tickCount + 11) % EVERY == 0) check(p);
        });
        bus.addListener((LivingDeathEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) WITNESSES.remove(p.getUUID()); });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> WITNESSES.remove(e.getEntity().getUUID()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> WITNESSES.remove(e.getEntity().getUUID()));
        StormNights.init();
    }

    /** One player's two-second look at every ordeal. */
    static void check(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive() || ORDEALS.isEmpty()) return;
        Set<String> mine = WITNESSES.get(player.getUUID());
        for (Map.Entry<String, BiPredicate<ServerPlayer, Boolean>> o : ORDEALS.entrySet()) {
            boolean witness = mine != null && mine.contains(o.getKey());
            boolean on = o.getValue().test(player, witness);
            if (on && !witness) {
                if (mine == null) WITNESSES.put(player.getUUID(), mine = new HashSet<>());
                mine.add(o.getKey());
            } else if (!on && witness) {
                mine.remove(o.getKey());
                ExileHints.fire(player, TRIGGER, o.getKey());
            }
        }
    }

    /** For an ordeal that ends at one stroke (an invasion beaten): every player named lived through it. */
    public static void survived(Iterable<ServerPlayer> players, String id) {
        for (ServerPlayer p : players) if (p.isAlive() && !p.isSpectator()) ExileHints.fire(p, TRIGGER, id);
    }
}
