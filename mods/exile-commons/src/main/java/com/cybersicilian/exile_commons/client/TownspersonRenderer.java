package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Specialist textures belong to the data pack supplying each definition. */
public class TownspersonRenderer extends HumanoidMobRenderer<TownspersonEntity, HumanoidModel<TownspersonEntity>> {
    private static final ResourceLocation DEFAULT_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "minecraft", "textures/entity/player/wide/steve.png");

    public TownspersonRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(TownspersonEntity entity) {
        return entity.skin().orElse(DEFAULT_TEXTURE);
    }
}
