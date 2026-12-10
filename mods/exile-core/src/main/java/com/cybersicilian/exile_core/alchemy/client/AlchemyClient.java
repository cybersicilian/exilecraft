package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.alchemy.AlchemyComponents;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.alchemy.BrewItem;
import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.alchemy.MortarItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Client side of alchemy: the cauldron's liquid, the parchment scheme beside it, vial tints, the bottles drawn on shelves and surfaces, tooltips for ground and coated items, and brine drawn as tinted water. */
public final class AlchemyClient {
    private AlchemyClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(AlchemyRegistry.CAULDRON_BE.get(), ctx -> new CauldronMapRenderer()));
        BaseFluids.init();
        QuickDrinkKey.init(modBus);   // Y drinks a belt flask (#2930)
        TensileKey.init(modBus);   // ; flips gravity under a tensile draught (#2927)
        modBus.addListener(BrewBottles::register);
        MotionClient.init();
        modBus.addListener(AlchemyClient::brine);
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(Brine.SOURCE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(Brine.FLOWING.get(), RenderType.translucent());
        }));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(SchemeOverlay.LAYER, SchemeOverlay::render));
        modBus.addListener((RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((ResourceManagerReloadListener) rm -> SchemeOverlay.clearIconCache()));
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register(
                (stack, tint) -> tint == 0 ? BrewItem.tint(stack) : 0xFFFFFFFF,
                AlchemyRegistry.FLASK.get(), AlchemyRegistry.DRAUGHT.get(), AlchemyRegistry.COATING_VIAL.get()));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            MortarItem.groundTooltip(e.getItemStack(), e.getToolTip());
            coated(e, e.getItemStack().get(AlchemyRegistry.COATING.get()));
            coated(e, e.getItemStack().get(AlchemyRegistry.COATING_SECOND.get()));   // a Poisoner's second (#2929)
        });
    }

    private static void coated(ItemTooltipEvent e, AlchemyComponents.Coating c) {
        if (c == null) return;
        e.getToolTip().add(Component.translatable("exile_core.alchemy.coated",
                Component.translatable("exile_core.alchemy.effect." + c.effect()), c.hits(), c.maxHits())
                .withStyle(ChatFormatting.GOLD));
    }

    private static final ResourceLocation WATER_STILL = ResourceLocation.withDefaultNamespace("block/water_still"),
            WATER_FLOW = ResourceLocation.withDefaultNamespace("block/water_flow"),
            WATER_OVERLAY = ResourceLocation.withDefaultNamespace("block/water_overlay");

    private static void brine(RegisterClientExtensionsEvent e) {
        e.registerFluidType(new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() { return WATER_STILL; }
            @Override public ResourceLocation getFlowingTexture() { return WATER_FLOW; }
            @Override public ResourceLocation getOverlayTexture() { return WATER_OVERLAY; }
            @Override public int getTintColor() { return Brine.TINT; }
        }, Brine.TYPE.get());
    }
}
