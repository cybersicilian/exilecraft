package com.cybersicilian.exile_legends.pace;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.invasion.InvasionData;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Feeds {@link TownPace}: the days a player is near a town, and townsfolk killed while a raid or invasion is on it. */
public final class PaceHooks implements TownEvents.Listener {
    /** What each of these takes out of a town, where a sack is 1 ({@code Pacing}'s hurt). */
    public static final double SACKED = 1, DISASTER = 0.5, RELIEF_LAPSED = 0.25, KILLED = 0.2;
    private static final int CHECK_TICKS = 100;

    private PaceHooks() {
    }

    public static void register(IEventBus game) {
        game.addListener(PaceHooks::onServerTick);
        TownEvents.register(new PaceHooks());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 7) return; // before the raids' and invasions' own checks (13, 21)
        TownPace pace = TownPace.get(server);
        long day = ChronicleData.day(server);
        Set<UUID> standing = new HashSet<>();
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            UUID id = t.settlement.id;
            standing.add(id);
            if (pace.tension(id).lastDay() == day) continue;
            ServerLevel level = RaidManager.level(server, t.dimension);
            if (level != null && RaidManager.watched(level, t.center)) pace.seen(id, day);
        }
        pace.keep(standing);
    }

    @Override
    public void died(Settlement town, Townsperson person, String how) {
        Towns.server().filter(server -> attacked(server, town.id))
                .ifPresent(server -> TownPace.get(server).hurt(town.id, KILLED));
    }

    private static boolean attacked(MinecraftServer server, UUID town) {
        RaidData raids = RaidData.get(server);
        InvasionData invasions = InvasionData.get(server);
        return raids.active != null && raids.active.town.equals(town)
                || invasions.active != null && invasions.active.town.equals(town);
    }
}
