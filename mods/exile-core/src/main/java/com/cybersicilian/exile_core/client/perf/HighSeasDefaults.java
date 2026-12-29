package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.Hardware;
import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.Util;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

/** High Seas 3.4.8 probes a patched Iris shader at world load. On Windows AMD that can crash at glShaderSource. */
public final class HighSeasDefaults {
    private HighSeasDefaults() {}

    /** Client setup runs on the render thread after config loading, even for Quick Play and fixed graphics tiers. */
    public static void apply() {
        try {
            apply(Util.getPlatform(), HardwareProbe.read(), FMLPaths.CONFIGDIR.get(),
                    ModConfigs.getConfigSet(ModConfig.Type.CLIENT));
        } catch (IOException | RuntimeException ex) {
            ExileCore.LOGGER.warn("Could not apply the Windows AMD sail default", ex);
        }
    }

    static boolean amd(Hardware hw) {
        String vendor = hw.vendor().strip().toLowerCase(Locale.ROOT);
        if (vendor.isEmpty()) return hw.renderer().toLowerCase(Locale.ROOT).matches(".*\\b(amd|ati|radeon)\\b.*");
        return vendor.matches("(amd|ati|advanced micro devices)\\b.*");
    }

    static void apply(Util.OS platform, Hardware hw, Path config, Iterable<ModConfig> clients) throws IOException {
        if (platform != Util.OS.WINDOWS || !amd(hw)) return;
        // Separate from first launch and Auto detection. Upgrade existing profiles once, then respect edits.
        Path marker = config.resolve("exile_core/windows-amd-sails-v1");
        if (Files.exists(marker)) return;
        for (ModConfig mod : clients) {
            if (!mod.getModId().equals("create_high_seas") || !(mod.getSpec() instanceof ModConfigSpec spec)
                    || !spec.isLoaded()) continue;
            if (!(spec.getValues().get("visual.shaderpackSails") instanceof ModConfigSpec.BooleanValue sails)) continue;
            if (sails.get()) {
                sails.set(false);
                // Saving fires Reloading, so High Seas refreshes its cached boolean before the first join.
                spec.save();
            }
            Files.createDirectories(marker.getParent());
            Files.createFile(marker);
            return;
        }
    }
}
