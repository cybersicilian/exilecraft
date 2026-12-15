package com.cybersicilian.exile_core.compat.celestials;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ByName;
import com.cybersicilian.exile_core.progress.Ordeals;
import java.lang.invoke.MethodHandle;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;

/**
 * Enhanced Celestials' lunar events as ordeals: a player who lives through a blood moon (or any other lunar event)
 * in its dimension fires {@link Ordeals#TRIGGER} with the event's id ({@code enhancedcelestials:blood_moon}). Read by
 * name ({@code EnhancedCelestials.lunarForecastWorldData(level).currentLunarEventHolder()}), so Core doesn't compile
 * against the mod. Loaded only with Enhanced Celestials.
 */
public final class LunarOrdeals {
    public static final String MODID = "enhancedcelestials";
    /** The lunar events tracked: Enhanced Celestials' default pack, the plain night ({@code default}) left out. */
    static final List<String> EVENTS = List.of("blood_moon", "super_blood_moon", "blue_moon", "super_blue_moon",
            "harvest_moon", "super_harvest_moon", "super_moon");

    /** The pack's own night that replaces the blood moon (#1172): the Dissonance pushes out (Frontier's SourMoon). */
    public static final String SOUR_MOON = "exile_core:sour_moon";

    private static MethodHandle forecast, current;

    private LunarOrdeals() {}

    public static void init() {
        forecast = ByName.method("dev.corgitaco.enhancedcelestials.EnhancedCelestials", "lunarForecastWorldData", true,
                Optional.class, Level.class);
        current = ByName.method("dev.corgitaco.enhancedcelestials.lunarevent.EnhancedCelestialsLunarForecastWorldData",
                "currentLunarEventHolder", false, Holder.class);
        if (forecast == null || current == null) {
            ExileCore.LOGGER.warn("Enhanced Celestials' forecast wasn't found by name; lunar events count for nothing");
            return;
        }
        for (String e : EVENTS) {
            String id = MODID + ":" + e;
            Ordeals.add(id, (player, witness) -> id.equals(now(player.level())));
        }
        Ordeals.add(SOUR_MOON, (player, witness) -> SOUR_MOON.equals(now(player.level())));
    }

    /** The lunar event over this level now ({@code enhancedcelestials:blood_moon}), or null on a plain night. */
    public static String now(Level level) {
        try {
            if (!(forecast.invoke(level) instanceof Optional<?> data) || data.isEmpty()) return null;
            if (!(current.invoke(data.get()) instanceof Holder<?> h)) return null;
            return h.unwrapKey().map(k -> k.location().toString()).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }
}
