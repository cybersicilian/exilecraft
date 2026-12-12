package com.cybersicilian.exile_core.map.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.client.MineTorioMapLayer;
import com.cybersicilian.exile_core.map.MapLayers;
import com.cybersicilian.exile_core.pollution.client.AirLayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Registers Exile Core's own map layers (#2105) on the client: air and charted nests, MineTorio's map extras, and the missile designator's target. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class MapLayersSetup {
    private MapLayersSetup() {
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            MapLayers.register(new AirLayer());
            if (ModList.get().isLoaded("minetorio")) MapLayers.register(new MineTorioMapLayer());
            if (ModList.get().isLoaded("hbm")) MapLayers.register(new com.cybersicilian.exile_core.compat.client.HbmDesignatorLayer());   // strike targets (#3413)
        });
    }
}
