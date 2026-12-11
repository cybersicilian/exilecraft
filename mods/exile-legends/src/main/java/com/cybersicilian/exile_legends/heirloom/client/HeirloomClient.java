package com.cybersicilian.exile_legends.heirloom.client;

import com.cybersicilian.exile_legends.heirloom.HeirloomInit;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Client registration for {@code exile_legends:heirloom}'s assembled-sprite BEWLR and resource reload cleanup (#3286). */
public final class HeirloomClient {
    private HeirloomClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new IClientItemExtensions() {
            @Nullable private HeirloomRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new HeirloomRenderer();
                return renderer;
            }
        }, HeirloomInit.HEIRLOOM.get()));
        modBus.addListener((RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((ResourceManagerReloadListener) rm -> HeirloomRenderer.clearCache()));
    }
}
