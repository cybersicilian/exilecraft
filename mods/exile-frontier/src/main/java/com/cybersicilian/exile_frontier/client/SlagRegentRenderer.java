package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.SlagRegentEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.BlazeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Placeholder look: a scaled-up vanilla blaze, full-bright, until the Regent's own model and texture land. No
 * Slag Regent art exists yet.
 */
public class SlagRegentRenderer extends MobRenderer<SlagRegentEntity, BlazeModel<SlagRegentEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/blaze.png");
    private static final float SCALE = 2.0F;

    public SlagRegentRenderer(EntityRendererProvider.Context context) {
        super(context, new BlazeModel<>(context.bakeLayer(ModelLayers.BLAZE)), 1.2F);
    }

    @Override
    protected void scale(SlagRegentEntity entity, PoseStack pose, float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected int getBlockLightLevel(SlagRegentEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(SlagRegentEntity entity) {
        return TEXTURE;
    }
}
