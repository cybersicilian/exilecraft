package com.cybersicilian.exile_core.crime.client;

import com.cybersicilian.exile_core.crime.CrimeItems;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** A thrown firebomb is drawn as its bottle (#1552). */
public final class CrimeClient {
    private CrimeClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(CrimeItems.THROWN_FIREBOMB.get(), ThrownItemRenderer::new));
    }
}
