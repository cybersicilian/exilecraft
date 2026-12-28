package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Locale;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPointForge;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The "Exilecraft" page in Video Settings (Sodium's screen, which Reese's Sodium Options keeps as the pack's one
 * video screen): a single Graphics profile switch. Sodium finds this class by its annotation; without Sodium it is
 * never loaded.
 */
@ConfigEntryPointForge(ExileCore.MODID)
public final class SodiumPerfPage implements ConfigEntryPoint {
    @Override
    public void registerConfigLate(ConfigBuilder b) {
        try {
            register(b);
        } catch (RuntimeException e) {
            // A Sodium API change must cost the page, not the video settings screen; /graphics still works.
            ExileCore.LOGGER.error("Graphics: could not add the Video Settings page; use /graphics", e);
        }
    }

    private static void register(ConfigBuilder b) {
        b.registerOwnModOptions()
                .setName("Exilecraft")
                .addPage(b.createOptionPage()
                        .setName(Component.translatable("exile_core.graphics.page"))
                        .addOptionGroup(b.createOptionGroup()
                                .addOption(b.createEnumOption(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "graphics_profile"),
                                                PerfClient.Choice.class)
                                        .setName(Component.translatable("exile_core.graphics.option"))
                                        .setEnabled(!PerfClient.compact())
                                        .setTooltip(c -> PerfClient.compact() ? PerfClient.compactHelp()
                                                : Component.translatable("exile_core.graphics.tooltip." + id(c)))
                                        .setElementNameProvider(c -> PerfClient.compact()
                                                ? Component.translatable("exile_core.graphics.compact")
                                                : c == PerfClient.Choice.AUTO
                                                ? Component.translatable("exile_core.graphics.choice.auto_with", PerfClient.tierName(PerfClient.tier()))
                                                : Component.translatable("exile_core.graphics.tier." + id(c)))
                                        .setImpact(OptionImpact.VARIES)
                                        .setDefaultValue(PerfClient.Choice.AUTO)
                                        .setStorageHandler(() -> {})
                                        .setBinding(PerfClient::choose, PerfClient::choice))));
    }

    private static String id(PerfClient.Choice c) {
        return c.name().toLowerCase(Locale.ROOT);
    }
}
