package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile_commons.client.FolkRenderer;
import com.cybersicilian.exile_legends.ExileLegends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Magpies and Former Selves reuse the existing humanoid {@link FolkRenderer} rig (#3242). */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HauntFoeClient {
    private HauntFoeClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(HauntInit.MAGPIE.get(), FolkRenderer::of);
        event.registerEntityRenderer(HauntInit.FORMER_SELF.get(), FolkRenderer::of);
    }
}
