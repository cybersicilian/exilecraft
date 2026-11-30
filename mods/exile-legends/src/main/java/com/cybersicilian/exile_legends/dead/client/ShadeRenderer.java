package com.cybersicilian.exile_legends.dead.client;

import com.cybersicilian.exile_legends.dead.DeadInit;
import com.cybersicilian.exile_legends.dead.ShadeEntity;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Placeholder look for a shade: the stray's pale, thin body, drawn see-through. */
public class ShadeRenderer extends HumanoidMobRenderer<ShadeEntity, HumanoidModel<ShadeEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/skeleton/stray.png");

    public ShadeRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.STRAY)), 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(ShadeEntity entity) {
        return TEXTURE;
    }

    @Override
    protected @Nullable RenderType getRenderType(ShadeEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        return RenderType.entityTranslucent(TEXTURE);
    }

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DeadInit.SHADE.get(), ShadeRenderer::new);
    }
}
