package com.hbm.ntm.client;

import com.hbm.ntm.fuel.NuclearFluids;
import com.hbm.ntm.rbmk.RbmkRegistry;
import com.hbm.ntm.rbmk.client.DisplayRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;

/**
 * Client side: each fluid draws as tinted water in tanks, pipes and machine gauges (no block, so no world render), and
 * its sealed bucket is NeoForge's fluid-container model filled with that tint, so buckets need no sprite of their own.
 */
public final class HbmClient {
    private static final ResourceLocation WATER_STILL = ResourceLocation.withDefaultNamespace("block/water_still"),
            WATER_FLOW = ResourceLocation.withDefaultNamespace("block/water_flow");

    private HbmClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(HbmClient::fluids);
        modBus.addListener(HbmClient::bucketTints);
        modBus.addListener(HbmClient::renderers);
        StrikeSky.init();   // the sky after a strike (#3412)
    }

    private static void fluids(RegisterClientExtensionsEvent e) {
        for (NuclearFluids.Chemical c : NuclearFluids.ALL) {
            e.registerFluidType(new IClientFluidTypeExtensions() {
                @Override public ResourceLocation getStillTexture() { return WATER_STILL; }
                @Override public ResourceLocation getFlowingTexture() { return WATER_FLOW; }
                @Override public int getTintColor() { return c.tint(); }
            }, c.type().get());
        }
    }

    /** The RBMK console's gauge and keypad draw their figures on their faces (#2525). */
    private static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(RbmkRegistry.DISPLAY_BE.get(), DisplayRenderer::new);
        // the mushroom cloud draws itself as particles (#3400)
        e.registerEntityRenderer(com.hbm.ntm.nuke.NukeRegistry.MUSHROOM_CLOUD.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        // the strategic missile draws as its airframe item, large (#2528)
        e.registerEntityRenderer(com.hbm.ntm.missile.MissileRegistry.MISSILE.get(),
                ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 4f, true));
    }

    private static void bucketTints(RegisterColorHandlersEvent.Item e) {
        for (NuclearFluids.Chemical c : NuclearFluids.ALL) e.register(new DynamicFluidContainerModel.Colors(), c.bucket().get());
    }
}
