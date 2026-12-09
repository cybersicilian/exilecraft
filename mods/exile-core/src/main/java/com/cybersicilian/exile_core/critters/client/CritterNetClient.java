package com.cybersicilian.exile_core.critters.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.critters.CritterNet;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import com.cybersicilian.exile_core.critters.SpecimenCase;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The netted critter's model: Bok's full net, or its fireproof full net when the net it holds is fireproof. Also the
 * specimen case's pins ({@link SpecimenCaseRenderer}).
 */
public final class CritterNetClient {
    private CritterNetClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(CritterNet.NETTED_CRITTER.get(),
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fireproof"),
                (stack, level, entity, seed) -> CritterNet.fireproof(stack) ? 1f : 0f)));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(SpecimenCase.BE.get(), SpecimenCaseRenderer::new));
    }
}
