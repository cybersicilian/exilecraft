package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;

/**
 * Puts one {@link PerfProfiles.Profile} into the game: vanilla's video options (each option's own callback rebuilds
 * what it must), Sodium's leaves and weather, and Iris's shaders with the Exile Lantern profile. Settings in
 * {@code pinned} (the player's own, {@link PerfSettings}) are left as they are. Render thread only.
 */
final class PerfApplier {
    private PerfApplier() {}

    /** Applies the profile around the pinned settings; returns every setting's value afterwards. */
    static Map<String, String> apply(PerfProfiles.Profile p, Set<String> pinned) {
        PerfSettings.applyVanilla(p, pinned);
        Minecraft mc = Minecraft.getInstance();
        if (PerfSettings.sodium()) {
            PerfProfiles.SodiumQuality leaves = pinned.contains(PerfSettings.LEAVES) ? null : p.leaves();
            PerfProfiles.SodiumQuality weather = pinned.contains(PerfSettings.WEATHER) ? null : p.weather();
            if (SodiumBridge.apply(leaves, weather) && mc.levelRenderer != null) mc.levelRenderer.allChanged();
        }
        if (PerfSettings.iris() && !pinned.contains(PerfSettings.SHADERS)) {
            try {
                IrisBridge.apply(p.shaders(), p.shaderProfile());
            } catch (RuntimeException | LinkageError e) {
                ExileCore.LOGGER.warn("Graphics: Iris refused the shader change", e);
            }
        }
        return PerfSettings.now();
    }

    /** Whether shaders are on now (false without Iris). */
    static boolean shadersOn() {
        return PerfSettings.iris() && IrisBridge.shadersOn();
    }
}
