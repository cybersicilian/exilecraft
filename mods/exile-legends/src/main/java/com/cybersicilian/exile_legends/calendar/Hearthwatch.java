package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_legends.factions.FactionStandings;
import com.cybersicilian.exile_legends.factions.Factions;
import com.cybersicilian.exile_legends.raids.invasion.InvasionManager;
import com.cybersicilian.exile_legends.world.ChronicleData;
import net.minecraft.server.MinecraftServer;

/**
 * Hearthwatch, the 7th of Longnight (docs/calendar.md, #1641): the longest night, which the Hollowed keep as the
 * Taking. At dusk the evening before, a watched town whose Hollowed standing is hostile is heralded the Hollowed Muster
 * through Legends' invasion framework ({@link InvasionManager#heraldNow}), so it comes on Hearthwatch night itself with
 * its herald, waves and boss bar. Nothing else changes: the muster keeps its unlock (the Tolling Ring) and its fit
 * rules, but no chance, pace or rest holds it back on this one night. One invasion at a time still holds: if another is
 * heralded or under way, the Taking passes that year.
 */
final class Hearthwatch {
    static final String FEAST = "hearthwatch";
    static final String MUSTER = "exile_legends:hollowed_muster";
    /** Dusk: the overworld's day time past sunset, before the night's invasion roll (which waits for full night). */
    private static final long DUSK = 12000L;

    /** The world day the muster was last heralded on, so one evening heralds it once. Not saved: the herald is. */
    private static long heralded = Long.MIN_VALUE;

    private Hearthwatch() {
    }

    /** One check: on the evening before Hearthwatch, from dusk, herald the muster if it has not been tonight. */
    static void check(MinecraftServer server) {
        long time = server.overworld().getDayTime() % 24000L;
        if (time < DUSK) return;
        long day = ChronicleData.day(server);
        if (day == heralded) return;
        long tomorrow = WorldCalendar.today(server) + 1;
        if (WorldCalendar.reckoning().feastOn(tomorrow).filter(f -> f.id().equals(FEAST)).isEmpty()) return;
        if (InvasionManager.heraldNow(server, MUSTER, t -> hostile(server, t))) heralded = day;
    }

    /** Whether the town stands hostile with the Hollowed (they are locked, so every town does until that changes). */
    static boolean hostile(MinecraftServer server, SettlementData.Town town) {
        return Factions.INSTANCE.ofInvasion(MUSTER)
                .map(f -> FactionStandings.get(server).tier(town.settlement.id, f) == FactionStanding.Tier.HOSTILE)
                .orElse(false);
    }
}
