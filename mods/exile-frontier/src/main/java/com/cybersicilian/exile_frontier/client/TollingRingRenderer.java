package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingRingEntity;
import com.cybersicilian.exile_frontier.client.model.TollingRingModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** The Tolling Ring's bronze hoop and bells, with its Resonance hub lit by {@code tolling_ring_glow.png}. */
public class TollingRingRenderer extends MobRenderer<TollingRingEntity, TollingRingModel> {
    private static final ResourceLocation TEXTURE = ExileFrontier.id("textures/entity/tolling_ring.png");
    private static final ResourceLocation GLOW = ExileFrontier.id("textures/entity/tolling_ring_glow.png");

    public TollingRingRenderer(EntityRendererProvider.Context context) {
        super(context, new TollingRingModel(context.bakeLayer(TollingRingModel.LAYER)), 1.6F);
        addLayer(new GlowLayer<>(this, GLOW));
    }

    @Override
    public ResourceLocation getTextureLocation(TollingRingEntity entity) {
        return TEXTURE;
    }
}
