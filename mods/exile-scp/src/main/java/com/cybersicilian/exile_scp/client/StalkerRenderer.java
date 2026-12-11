package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.stalker.StalkerEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the stalker on the plain humanoid frame, stretched tall and thin, with its (possibly mutated) texture. Its own
 * model waits on the art pass (#3281).
 */
public final class StalkerRenderer extends HumanoidMobRenderer<StalkerEntity, HumanoidModel<StalkerEntity>> {
    public StalkerRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.3F);
    }

    @Override
    protected void scale(StalkerEntity entity, com.mojang.blaze3d.vertex.PoseStack pose, float partialTick) {
        pose.scale(0.8F, 1.1F, 0.8F);
    }

    @Override
    public ResourceLocation getTextureLocation(StalkerEntity entity) {
        return SpecimenTextures.forSpecimen(entity, "stalker");
    }
}
