package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.neoforged.fml.ModList;

/**
 * Puts one {@link PerfProfiles.Profile} into the game: vanilla's video options (each option's own callback rebuilds
 * what it must), Sodium's leaves and weather, and Iris's shaders with the Exile Lantern profile. Render thread only.
 */
final class PerfApplier {
    private PerfApplier() {}

    static void apply(PerfProfiles.Profile p) {
        Minecraft mc = Minecraft.getInstance();
        Options o = mc.options;
        o.renderDistance().set(p.renderDistance());
        o.simulationDistance().set(p.simulationDistance());
        o.graphicsMode().set(p.graphics());
        o.ambientOcclusion().set(p.smoothLighting());
        o.biomeBlendRadius().set(p.biomeBlend());
        o.particles().set(p.particles());
        o.entityDistanceScaling().set(p.entityDistance());
        o.entityShadows().set(p.entityShadows());
        o.mipmapLevels().set(p.mipmaps());
        o.cloudStatus().set(p.clouds());
        o.save();
        ModList mods = ModList.get();
        if (mods.isLoaded("sodium") && SodiumBridge.apply(p.leaves(), p.weather()) && mc.levelRenderer != null) {
            mc.levelRenderer.allChanged();
        }
        if (mods.isLoaded("iris")) {
            try {
                IrisBridge.apply(p.shaders(), p.shaderProfile());
            } catch (RuntimeException | LinkageError e) {
                ExileCore.LOGGER.warn("Graphics: Iris refused the shader change", e);
            }
        }
    }

    /** Whether shaders are on now (false without Iris). */
    static boolean shadersOn() {
        return ModList.get().isLoaded("iris") && IrisBridge.shadersOn();
    }
}
