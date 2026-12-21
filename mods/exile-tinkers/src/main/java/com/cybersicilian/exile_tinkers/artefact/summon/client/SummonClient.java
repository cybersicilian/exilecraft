package com.cybersicilian.exile_tinkers.artefact.summon.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.artefact.summon.Summons;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Phantom;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SummonClient {
    private SummonClient() {}
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SummonModel.DRAGON, SummonModel::dragon);
        event.registerLayerDefinition(SummonModel.SERPENT, SummonModel::serpent);
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Summons.WYRMLING.get(), DragonRenderer::new);
        event.registerEntityRenderer(Summons.BEAD_SERPENT.get(), SerpentRenderer::new);
    }
    private static final class DragonRenderer extends MobRenderer<Phantom, SummonModel<Phantom>> {
        DragonRenderer(EntityRendererProvider.Context context) { super(context, new SummonModel<>(context.bakeLayer(SummonModel.DRAGON), true), 0.4F); }
        @Override public ResourceLocation getTextureLocation(Phantom entity) { return ExileTinkers.id("textures/entity/wyrmling.png"); }
    }
    private static final class SerpentRenderer extends MobRenderer<Endermite, SummonModel<Endermite>> {
        SerpentRenderer(EntityRendererProvider.Context context) { super(context, new SummonModel<>(context.bakeLayer(SummonModel.SERPENT), false), 0.2F); }
        @Override public ResourceLocation getTextureLocation(Endermite entity) { return ExileTinkers.id("textures/entity/bead_serpent.png"); }
    }
}
