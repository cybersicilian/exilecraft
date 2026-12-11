package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.gemcrab.GemCrabEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Draws the gem crab with its (possibly mutated) texture. */
public final class GemCrabRenderer extends MobRenderer<GemCrabEntity, GemCrabModel> {
    public GemCrabRenderer(EntityRendererProvider.Context context) {
        super(context, new GemCrabModel(context.bakeLayer(GemCrabModel.LAYER)), 0.4F);
    }

    @Override
    public ResourceLocation getTextureLocation(GemCrabEntity entity) {
        return SpecimenTextures.forSpecimen(entity, "gem_crab");
    }
}
