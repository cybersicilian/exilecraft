package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.alchemy.AlchemyComponents;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.alchemy.BrewItem;
import com.cybersicilian.exile_core.alchemy.MortarItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Client side of alchemy: the cauldron's liquid, the parchment scheme beside it, vial tints, the bottles drawn on shelves and surfaces, and tooltips for ground and coated items. */
public final class AlchemyClient {
    private AlchemyClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(AlchemyRegistry.CAULDRON_BE.get(), ctx -> new CauldronMapRenderer()));
        modBus.addListener(BrewBottles::register);
        MotionClient.init();
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(SchemeOverlay.LAYER, SchemeOverlay::render));
        modBus.addListener((RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((ResourceManagerReloadListener) rm -> SchemeOverlay.clearIconCache()));
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register(
                (stack, tint) -> tint == 0 ? BrewItem.tint(stack) : 0xFFFFFFFF,
                AlchemyRegistry.FLASK.get(), AlchemyRegistry.DRAUGHT.get(), AlchemyRegistry.COATING_VIAL.get()));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            MortarItem.groundTooltip(e.getItemStack(), e.getToolTip());
            AlchemyComponents.Coating c = e.getItemStack().get(AlchemyRegistry.COATING.get());
            if (c != null) {
                e.getToolTip().add(Component.translatable("exile_core.alchemy.coated",
                        Component.translatable("exile_core.alchemy.effect." + c.effect()), c.hits(), c.maxHits())
                        .withStyle(ChatFormatting.GOLD));
            }
        });
    }
}
