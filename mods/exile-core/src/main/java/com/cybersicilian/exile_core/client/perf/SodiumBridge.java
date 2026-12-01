package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.gui.SodiumOptions;

/** Sodium's leaves and weather quality. Only loaded when Sodium is ({@link PerfApplier}, {@link PerfSettings}). */
final class SodiumBridge {
    private SodiumBridge() {}

    /** Sodium's video settings screen (every video option), coming back to {@code parent}. */
    static net.minecraft.client.gui.screens.Screen screen(net.minecraft.client.gui.screens.Screen parent) {
        return net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen.createScreen(parent);
    }

    static String leaves() {
        return PerfSettings.text(SodiumClientMod.options().quality.leavesQuality);
    }

    static String weather() {
        return PerfSettings.text(SodiumClientMod.options().quality.weatherQuality);
    }

    /**
     * Sets either or both (null leaves one as it is) and saves Sodium's file; true when leaves changed (the terrain
     * must be rebuilt).
     */
    static boolean apply(PerfProfiles.SodiumQuality leaves, PerfProfiles.SodiumQuality weather) {
        SodiumOptions o = SodiumClientMod.options();
        if (o.isReadOnly() || (leaves == null && weather == null)) return false;
        boolean leavesChanged = false;
        if (leaves != null) {
            SodiumOptions.LeavesQuality newLeaves = SodiumOptions.LeavesQuality.valueOf(leaves.name());
            leavesChanged = o.quality.leavesQuality != newLeaves;
            o.quality.leavesQuality = newLeaves;
        }
        if (weather != null) o.quality.weatherQuality = SodiumOptions.WeatherQuality.valueOf(weather.name());
        try {
            SodiumOptions.writeToDisk(o);
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Graphics: can't save Sodium's options: {}", e.getMessage());
        }
        return leavesChanged;
    }
}
