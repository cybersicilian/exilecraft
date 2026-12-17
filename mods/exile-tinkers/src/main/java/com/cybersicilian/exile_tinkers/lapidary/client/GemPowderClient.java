package com.cybersicilian.exile_tinkers.lapidary.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.lapidary.GemPowder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Every gem powder is one grey drawing, tinted its dye's colour. */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GemPowderClient {
    private GemPowderClient() {
    }

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        GemPowder.ITEMS.forEach((dye, item) -> event.register((stack, tint) -> dye.getTextureDiffuseColor(), item.get()));
    }
}
