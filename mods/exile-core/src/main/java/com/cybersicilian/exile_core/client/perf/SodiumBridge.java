package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.gui.SodiumOptions;

/** Sodium's leaves and weather quality. Only loaded when Sodium is ({@link PerfApplier}). */
final class SodiumBridge {
    private SodiumBridge() {}

    /** Sets both and saves Sodium's file; true when leaves changed (the terrain must be rebuilt). */
    static boolean apply(PerfProfiles.SodiumQuality leaves, PerfProfiles.SodiumQuality weather) {
        SodiumOptions o = SodiumClientMod.options();
        if (o.isReadOnly()) return false;
        SodiumOptions.LeavesQuality newLeaves = SodiumOptions.LeavesQuality.valueOf(leaves.name());
        boolean leavesChanged = o.quality.leavesQuality != newLeaves;
        o.quality.leavesQuality = newLeaves;
        o.quality.weatherQuality = SodiumOptions.WeatherQuality.valueOf(weather.name());
        try {
            SodiumOptions.writeToDisk(o);
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Graphics: can't save Sodium's options: {}", e.getMessage());
        }
        return leavesChanged;
    }
}
