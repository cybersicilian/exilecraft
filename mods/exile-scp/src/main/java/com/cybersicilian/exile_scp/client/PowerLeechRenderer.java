package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.leech.PowerLeechEntity;
import net.minecraft.client.model.SilverfishModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the power leech on the silverfish's segmented body (its own texture, on the silverfish's 64 by 32 layout),
 * lit at full brightness while it is latched and feeding, so a feeding leech glows in a dim room.
 */
public final class PowerLeechRenderer extends MobRenderer<PowerLeechEntity, SilverfishModel<PowerLeechEntity>> {
    public PowerLeechRenderer(EntityRendererProvider.Context context) {
        super(context, new SilverfishModel<>(context.bakeLayer(ModelLayers.SILVERFISH)), 0.25F);
    }

    @Override
    public ResourceLocation getTextureLocation(PowerLeechEntity entity) {
        return SpecimenTextures.forSpecimen(entity, "power_leech");
    }

    @Override
    protected int getBlockLightLevel(PowerLeechEntity entity, net.minecraft.core.BlockPos pos) {
        return entity.isLatched() ? 15 : super.getBlockLightLevel(entity, pos);
    }
}
