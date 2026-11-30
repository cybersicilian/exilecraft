package com.cybersicilian.exile_legends.heat;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Heat that reads the material table (Living world idea 12). Off with {@code enabled = false} in exile_legends-heat.toml. */
public final class HeatInit {
    private HeatInit() {}

    public static void init(IEventBus modBus) {
        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.COMMON, HeatConfig.SPEC, "exile_legends-heat.toml");
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(new HeatEvents.Loader()));
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> HeatEvents.clearCache());
        NeoForge.EVENT_BUS.addListener((BlockEvent.NeighborNotifyEvent e) -> HeatEvents.neighborNotify(e));
    }
}
