package com.cybersicilian.exile_frontier.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Draws the parent model a second time with an emissive texture (molten metal, Resonance light), full-bright and
 * additive like a spider's eyes. The brightness function (0 to 1) lets a mob pulse or cool its glow; transparent
 * texels in the glow texture add nothing.
 */
public class GlowLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    /** How bright the glow is this frame, 0 (off) to 1 (full). */
    @FunctionalInterface
    public interface Brightness<T> {
        float at(T entity, float partialTick);
    }

    private static final int FULL_BRIGHT = 0xF000F0;
    private final RenderType type;
    private final Brightness<T> brightness;

    public GlowLayer(RenderLayerParent<T, M> parent, ResourceLocation texture, Brightness<T> brightness) {
        super(parent);
        this.type = RenderType.eyes(texture);
        this.brightness = brightness;
    }

    public GlowLayer(RenderLayerParent<T, M> parent, ResourceLocation texture) {
        this(parent, texture, (entity, partialTick) -> 1.0F);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing,
            float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        int level = Mth.floor(Mth.clamp(brightness.at(entity, partialTick), 0.0F, 1.0F) * 255.0F);
        if (level == 0) {
            return;
        }
        // The eyes render type adds colour, so scaling RGB dims the glow.
        getParentModel().renderToBuffer(pose, buffers.getBuffer(type), FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color(255, level, level, level));
    }
}
