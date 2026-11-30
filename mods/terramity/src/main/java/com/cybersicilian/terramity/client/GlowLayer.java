package com.cybersicilian.terramity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** Draws a second, full-bright texture over the model (Terramity's "<texture>glow.png" layers), as eyes do. */
public final class GlowLayer<T extends GeoAnimatable> extends GeoRenderLayer<T> {
    private final Function<T, String> glowTexture;

    public GlowLayer(GeoRenderer<T> renderer, Function<T, String> glowTexture) {
        super(renderer);
        this.glowTexture = glowTexture;
    }

    @Override
    public void render(PoseStack pose, T animatable, BakedGeoModel model, RenderType type, MultiBufferSource buffers,
                       VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        RenderType glow = RenderType.eyes(PortGeoModel.entityTexture(glowTexture.apply(animatable)));
        getRenderer().reRender(model, pose, buffers, animatable, glow, buffers.getBuffer(glow), partialTick,
                0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
    }
}
