package com.cybersicilian.exile_core.pottery.client;

import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of pottery: the block entity renderers, and the aim outline on clay being formed. */
public final class PotteryClient {
    private PotteryClient() {}

    public static void init(IEventBus modBus) {
        ClayAim.init();
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(PotteryRegistry.GUARD.get(), GuardRenderer::new);
            e.registerBlockEntityRenderer(PotteryRegistry.CLAY_FORMING_BE.get(), ctx -> new ClayFormingRenderer());
            e.registerBlockEntityRenderer(PotteryRegistry.PIT_KILN_BE.get(), ctx -> new PotteryRenderers.Kiln());
            e.registerBlockEntityRenderer(PotteryRegistry.CRUCIBLE_BE.get(), ctx -> new PotteryRenderers.Crucible());
            e.registerBlockEntityRenderer(PotteryRegistry.MOULD_BE.get(), ctx -> new PotteryRenderers.Mould());
            e.registerBlockEntityRenderer(PotteryRegistry.KILN_HATCH_BE.get(), ctx -> new PotteryRenderers.Hatch());
        });
    }
}
