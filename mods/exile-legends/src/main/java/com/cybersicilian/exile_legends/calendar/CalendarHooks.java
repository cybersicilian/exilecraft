package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.CalendarEvents;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_legends.reeve.ReeveRules;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * The calendar in the Chronicle (docs/calendar.md): on Bellmorn, the year's first morning, a line names the towns
 * whose bells rang the year in, so the Chronicle and the Archive read year by year. The line has no place (0, 0), as
 * the Chronicle's other placeless lines do.
 */
public final class CalendarHooks {
    /** Towns named one by one up to this many; past it, a count. */
    private static final int NAMED = 3;

    private CalendarHooks() {}

    public static void init() {
        CalendarEvents.register(CalendarHooks::dayTurned);
    }

    static void dayTurned(MinecraftServer server, long day) {
        if (WorldCalendar.reckoning().feastOn(day).filter(f -> f.id().equals("bellmorn")).isEmpty()) return;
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
