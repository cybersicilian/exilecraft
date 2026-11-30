package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingBellEntity;
import com.cybersicilian.exile_frontier.client.model.TollingBellModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** A loose bell broken off the Tolling Ring. */
public class TollingBellRenderer extends MobRenderer<TollingBellEntity, TollingBellModel> {
    private static final ResourceLocation TEXTURE = ExileFrontier.id("textures/entity/tolling_bell.png");

    public TollingBellRenderer(EntityRendererProvider.Context context) {
        super(context, new TollingBellModel(context.bakeLayer(TollingBellModel.LAYER)), 0.35F);
    }

    @Override
    public ResourceLocation getTextureLocation(TollingBellEntity entity) {
        return TEXTURE;
    }
}
