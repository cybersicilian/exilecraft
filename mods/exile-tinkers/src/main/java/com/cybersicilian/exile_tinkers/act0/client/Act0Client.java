package com.cybersicilian.exile_tinkers.act0.client;

import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.recipes.AssemblyPages;
import com.cybersicilian.exile_tinkers.recipes.KnappingPages;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Act 0's client side: the knapping surface's and the carving's renderers, and the pages that show the work. */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class Act0Client {
    private Act0Client() {
    }

    @SubscribeEvent
    public static void addPages(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            RecipeBook.add(KnappingPages::write);
            RecipeBook.add(AssemblyPages::write);
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Act0.KNAP_SURFACE_ENTITY.get(), KnapSurfaceRenderer::new);
        event.registerBlockEntityRenderer(Act0.CARVING_ENTITY.get(), CarvingRenderer::new);
    }
}
