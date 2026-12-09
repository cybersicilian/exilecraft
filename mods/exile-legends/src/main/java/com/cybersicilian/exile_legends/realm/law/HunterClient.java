package com.cybersicilian.exile_legends.realm.law;

import com.cybersicilian.exile_commons.client.FolkRenderer;
import com.cybersicilian.exile_legends.ExileLegends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Bounty hunters are drawn like the road's travellers, in the {@code bounty_hunter} clothes of travellers.json. */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HunterClient {
    private HunterClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(HunterInit.HUNTER.get(), FolkRenderer::of);
    }
}
