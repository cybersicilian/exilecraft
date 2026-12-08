package com.cybersicilian.exile_command.delve.client;

import com.cybersicilian.exile_command.ExileCommand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Lays route slips over the pack's map (#2663) when Exile Core, which draws the map's layers, is loaded. */
@EventBusSubscriber(modid = ExileCommand.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class DelveClient {
    private DelveClient() {
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        if (ModList.get().isLoaded("exile_core")) e.enqueueWork(RouteSlipLayer::register);
    }
}
