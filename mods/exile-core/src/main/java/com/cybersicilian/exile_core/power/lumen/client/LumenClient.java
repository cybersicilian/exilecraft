package com.cybersicilian.exile_core.power.lumen.client;

import com.cybersicilian.exile_core.power.lumen.LumenLens;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of the Lumen Lens (#2419): the lumen and what it carries, drawn by {@link LumenRenderer}. */
public final class LumenClient {
    private LumenClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(LumenLens.BE.get(), LumenRenderer::new));
    }
}
