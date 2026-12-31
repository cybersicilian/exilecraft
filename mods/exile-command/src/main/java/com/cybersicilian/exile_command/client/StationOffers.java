package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_command.net.UnitState;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.role.RoleKind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.neoforge.network.PacketDistributor;

/** A local suggestion, never proof of employment. Command and Payroll still decide on the server. */
final class StationOffers {
    record Hand(int id, UUID person, Component name) {}
    private record Request(Hand hand, int until) {}
    private final Map<BlockPos, Request> waiting = new HashMap<>();
    private final TacticalScreen screen;
    private TownView seen;
    private int clock;

    StationOffers(TacticalScreen screen) { this.screen = screen; }

    static boolean eligible(UnitState hand) {
        return (hand.role() == RoleKind.WORKER || hand.role() == RoleKind.CIVILIAN)
                && hand.health() > 0 && hand.task().free() && hand.station().isEmpty()
                && hand.order().isEmpty() && hand.by().isEmpty();
    }

    static boolean vacant(TownView.Station station) {
        return station.state() == TownView.State.IDLE && station.hand() < 0;
    }

    private boolean available(PathfinderMob mob) {
        if (!mob.isAlive() || !screen.selected.isEmpty() && !screen.selected.contains(mob.getId())) return false;
        if (!UnitBook.state(mob.getId()).map(StationOffers::eligible).orElse(false)) return false;
        for (var pending : waiting.values()) if (pending.hand().person().equals(mob.getUUID())) return false;
        return true;
    }

    /** Filter to the selected units when there are any. Preserve an identity across sight-order changes. */
    List<Hand> choices() {
        if (screen.planning) return List.of();
        return screen.inSight.stream().filter(this::available)
                .map(mob -> new Hand(mob.getId(), mob.getUUID(), Draw.name(mob)))
                .sorted(java.util.Comparator.comparing((Hand h) -> h.name().getString(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Hand::person)).toList();
    }

    boolean waiting(BlockPos at) { return waiting.containsKey(at); }

    void request(TownView.Station station, Hand suggested) {
        if (screen.planning || !vacant(station) || waiting(station.at())) return;
        if (suggested == null) {
            screen.toast(message("no_worker"));
            return;
        }
        // Recheck the exact displayed hand. Never substitute the next person just before a click.
        for (var mob : screen.inSight) {
            if (suggested.id() != mob.getId() || !suggested.person().equals(mob.getUUID()) || !available(mob)) continue;
            if (Minecraft.getInstance().getConnection() == null) return;
            PacketDistributor.sendToServer(new CommandNetwork.Command(
                    List.of(mob.getId()), OrderKind.WORK, station.at(), -1, false, Stance.DEFENSIVE, Direction.NORTH));
            waiting.put(station.at(), new Request(suggested, clock + 120));
            screen.toast(message("request", suggested.name()));
            return;
        }
        screen.toast(TownInk.word("pick_again"));
    }

    void tick() {
        clock++;
        if (waiting.isEmpty()) return;
        var town = TownLayer.view();
        if (town != seen) {
            seen = town;
            var level = Minecraft.getInstance().level;
            for (var station : town.stations()) {
                var request = waiting.get(station.at());
                if (request == null || station.hand() < 0) continue;
                waiting.remove(station.at());
                var hand = request.hand();
                var actor = level == null ? null : level.getEntity(station.hand());
                boolean matches = hand.id() == station.hand() && actor != null && hand.person().equals(actor.getUUID());
                screen.toast(message(matches ? "assigned" : "unconfirmed", hand.name()));
            }
        }
        // A view normally refreshes every 40 ticks. Timeouts never retry or infer a refusal.
        waiting.values().removeIf(r -> {
            if (clock < r.until()) return false;
            screen.toast(message("unconfirmed", r.hand().name()));
            return true;
        });
    }

    static Component message(String key, Object... args) {
        return Component.translatable("town_page.exile_command." + key, args);
    }
}
