package com.cybersicilian.exile_core.variant.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.variant.VariantShot;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** A variant mob's shard or bolt is drawn as its item until it has art of its own (#2182). */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class VariantShotClient {
    private VariantShotClient() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(VariantShot.TYPE.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.75F, true));
    }
}
