package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.composer.ComposerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Draws the Composer with its (possibly mutated) texture. */
public final class ComposerRenderer extends MobRenderer<ComposerEntity, ComposerModel> {
    public ComposerRenderer(EntityRendererProvider.Context context) {
        super(context, new ComposerModel(context.bakeLayer(ComposerModel.LAYER)), 0.6F);
    }

    @Override
    public ResourceLocation getTextureLocation(ComposerEntity entity) {
        return SpecimenTextures.forSpecimen(entity, "composer");
    }
}
