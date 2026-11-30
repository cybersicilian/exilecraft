package com.cybersicilian.exile_core.workshop.client;

import com.cybersicilian.exile_core.workshop.Workshops;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of workshops: the appliances' batch renderer (docs/workshops-in-the-world.md). */
public final class WorkshopClient {
    private WorkshopClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(Workshops.APPLIANCE_BE.get(), ApplianceRenderer::new));
    }
}
