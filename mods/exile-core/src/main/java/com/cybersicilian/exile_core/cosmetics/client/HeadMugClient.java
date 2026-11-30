package com.cybersicilian.exile_core.cosmetics.client;

import com.cybersicilian.exile_core.cosmetics.HeadMugs;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Client side of head mugs: the placed mug's renderer and the item's. */
public final class HeadMugClient {
    private HeadMugClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(HeadMugs.BLOCK_ENTITY.get(), ctx -> new HeadMugRenderer(ctx.getModelSet())));
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new IClientItemExtensions() {
            @Nullable private HeadMugRenderer.ItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new HeadMugRenderer.ItemRenderer();
                return renderer;
            }
        }, HeadMugs.ITEM.get()));
    }
}
