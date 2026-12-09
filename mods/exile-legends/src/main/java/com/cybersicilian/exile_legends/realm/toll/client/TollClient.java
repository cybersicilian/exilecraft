package com.cybersicilian.exile_legends.realm.toll.client;

import com.cybersicilian.exile_legends.realm.toll.TollInit;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The toll post's board, painted on the client (#1914). */
public final class TollClient {
    private TollClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(TollInit.POST_ENTITY.get(), TollPostRenderer::new));
    }
}
