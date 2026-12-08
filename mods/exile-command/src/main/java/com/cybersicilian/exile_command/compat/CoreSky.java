package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/**
 * The local sun as Exile Core works it out over the globe (docs/sky.md), for the cavern towns' lamp-day (#2662).
 * Without Core, or where the sun is not local, the overworld's own clock.
 */
public final class CoreSky {
    private CoreSky() {
    }

    /** Vanilla's time of day (0 noon, 0.5 midnight) over a surface column of the overworld. */
    public static double timeOfDay(ServerLevel overworld, int x, int z) {
        if (ModList.get().isLoaded("exile_core")) {
            double t = LocalSky.timeOfDayAt(overworld, x, z);
            if (!Double.isNaN(t)) return t;
        }
        return overworld.getTimeOfDay(1.0F);
    }
}
