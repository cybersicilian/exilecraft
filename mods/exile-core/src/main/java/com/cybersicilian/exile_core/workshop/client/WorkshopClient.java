package com.cybersicilian.exile_core.workshop.client;

import net.neoforged.bus.api.IEventBus;

/** Client side of workshops: the appliances' batch renderer (docs/workshops-in-the-world.md). */
public final class WorkshopClient {
    private WorkshopClient() {}

    public static void init(IEventBus modBus) {
        ApplianceRenderer.register(modBus);
    }
}
