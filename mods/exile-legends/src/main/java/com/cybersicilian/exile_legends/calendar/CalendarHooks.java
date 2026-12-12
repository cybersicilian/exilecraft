package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.CalendarEvents;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.reeve.ReeveRules;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The feasts' verbs (docs/calendar.md, #1641). On Bellmorn, the year's first morning, every town's bell rings aloud at
 * its hall for whoever is in earshot, and a Chronicle line names the towns whose bells rang the year in, so the
 * Chronicle and the Archive read year by year (the line has no place (0, 0), as the Chronicle's other placeless lines
 * do). Starfall Night's sky is {@link StarfallNight}; Hearthwatch's muster is {@link Hearthwatch}; Harvest Home's
 * festival is {@link HarvestHome}.
 */
public final class CalendarHooks {
    /** Towns named one by one up to this many; past it, a count. */
    private static final int NAMED = 3;
    private static final int CHECK_TICKS = 40;
    /** Bellmorn's peals: how many, how far apart, and how far a hall's bell carries (the sound's own reach at its volume). */
    private static final int PEALS = 3;
    private static final int PEAL_TICKS = 30;
    private static final float BELL_VOLUME = 6.0F;
    private static final double EARSHOT = 16.0 * BELL_VOLUME;

    /** Peals still to ring this Bellmorn morning, and the server tick of the next. Not saved: a restart lets them go. */
    private static int pealsLeft;
    private static int nextPeal;

    private CalendarHooks() {}

    public static void init() {
        CalendarEvents.register(CalendarHooks::dayTurned);
        HarvestHome.init();   // Harvest Home and the meeting bell's festival (#1181)
        NeoForge.EVENT_BUS.addListener(CalendarHooks::tick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> StarfallNight.left(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> {
            StarfallNight.clear();
            pealsLeft = 0;
        });
    }

    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        if (pealsLeft > 0 && now >= nextPeal) {
            peal(server, PEALS - pealsLeft);
            pealsLeft--;
            nextPeal = now + PEAL_TICKS;
        }
        if (now % CHECK_TICKS != 7) return;
        StarfallNight.check(server);
        Hearthwatch.check(server);
        WinterGiants.check(server);
    }

    /** One peal of every town's bell, at its hall, where a player is in earshot; the last peal lowest. */
    private static void peal(MinecraftServer server, int n) {
        float pitch = n == PEALS - 1 ? 0.8F : 1.0F;
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            ServerLevel level = RaidManager.level(server, t.dimension);
            // Only by day: a hall's bell at night is a toll, and a loud enough toll summons the Long Toll (#1171).
            // Night over the hall itself, as the toll reads it (InvasionToll, #1689).
            BlockPos hall = t.center;
            if (level == null || LocalSky.isNightAt(level, hall)) continue;
            if (!level.hasNearbyAlivePlayer(hall.getX() + 0.5, hall.getY() + 0.5, hall.getZ() + 0.5, EARSHOT)) continue;
            level.playSound(null, hall, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, BELL_VOLUME, pitch);
        }
    }

    static void dayTurned(MinecraftServer server, long day) {
        if (WorldCalendar.reckoning().feastOn(day).filter(f -> f.id().equals("bellmorn")).isEmpty()) return;
        pealsLeft = PEALS;
        nextPeal = server.getTickCount();
        List<String> towns = new ArrayList<>();
        for (SettlementData.Town t : SettlementData.get(server).towns()) towns.add(t.settlement.name);
        ServerLevel overworld = server.overworld();
        BlockPos nowhere = new BlockPos(0, overworld.getSeaLevel(), 0);
        if (towns.isEmpty()) {
            ChronicleData.record(overworld, "year_unrung", nowhere, Map.of(), List.of(), true);
        } else {
            ChronicleData.record(overworld, "year_rung", nowhere, Map.of("towns", named(towns)), List.of(), true);
        }
    }

    /** "Brookmere", "Brookmere and Saltmarsh", "Brookmere, Saltmarsh and Wellford", "nine towns". */
    static String named(List<String> towns) {
        int n = towns.size();
        if (n > NAMED) return ReeveRules.words(n) + " towns";
        if (n == 1) return towns.get(0);
        return String.join(", ", towns.subList(0, n - 1)) + " and " + towns.get(n - 1);
    }
}
