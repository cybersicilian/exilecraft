package com.hbm.ntm.client;

import com.hbm.ntm.fuel.NuclearFluids;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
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

    private static void bucketTints(RegisterColorHandlersEvent.Item e) {
        for (NuclearFluids.Chemical c : NuclearFluids.ALL) e.register(new DynamicFluidContainerModel.Colors(), c.bucket().get());
    }
}
