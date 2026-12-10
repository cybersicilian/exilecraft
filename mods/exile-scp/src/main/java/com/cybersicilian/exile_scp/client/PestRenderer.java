package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.pest.PestEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Draws the pest with its (possibly mutated) texture. */
public final class PestRenderer extends MobRenderer<PestEntity, PestModel> {
    public PestRenderer(EntityRendererProvider.Context context) {
        super(context, new PestModel(context.bakeLayer(PestModel.LAYER)), 0.25F);
    }

    @Override
    public ResourceLocation getTextureLocation(PestEntity entity) {
        return SpecimenTextures.forSpecimen(entity, "pest");
    }
}
