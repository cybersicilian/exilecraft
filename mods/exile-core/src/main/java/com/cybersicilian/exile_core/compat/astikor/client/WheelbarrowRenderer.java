package com.cybersicilian.exile_core.compat.astikor.client;

import com.cybersicilian.exile_core.compat.astikor.WheelbarrowEntity;
import com.jusipat.astikorcartsredux.client.renderer.entity.DrawnRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the barrow in its own wood ({@link WheelbarrowClient} paints the texture) and the load heaped in its tray as
 * the carts' is ({@link LoadPile}), tilting with the tray.
 */
public final class WheelbarrowRenderer extends DrawnRenderer<WheelbarrowEntity, WheelbarrowModel> {
    public WheelbarrowRenderer(EntityRendererProvider.Context context) {
        super(context, new WheelbarrowModel(context.bakeLayer(WheelbarrowModel.LAYER)));
        this.shadowRadius = 0.6F;
    }

    @Override
    protected void renderContents(WheelbarrowEntity barrow, float delta, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        model.body().translateAndRotate(pose);
        LoadPile.draw(barrow, LoadPile.WHEELBARROW, barrow.getCargo(), pose, buffers, light);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(WheelbarrowEntity barrow) {
        return WheelbarrowClient.texture(barrow.getWoodType());
    }
}
