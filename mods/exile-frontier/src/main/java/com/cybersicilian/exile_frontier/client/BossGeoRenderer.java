package com.cybersicilian.exile_frontier.client;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * How Frontier draws a GeckoLib boss or its parts: the model at the size it was built, its {@code *_glowmask.png}
 * full bright over it (molten seams, star glass), and see-through texels drawn see-through, so a storm glass shows
 * the storm inside. A boss dies by its own death clip, so vanilla's sideways topple and red death tint are left
 * out: it tints red only while hurt. Each boss brings only its {@link GeoModel} and shadow.
 */
public class BossGeoRenderer<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
    public BossGeoRenderer(EntityRendererProvider.Context context, GeoModel<T> model, float shadow) {
        super(context, model);
        this.shadowRadius = shadow;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public RenderType getRenderType(T animatable, ResourceLocation texture, @Nullable MultiBufferSource buffers,
            float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    protected float getDeathMaxRotation(T animatable) {
        return 0.0F;
    }

    @Override
    public int getPackedOverlay(T animatable, float u, float partialTick) {
        boolean hurt = animatable instanceof LivingEntity living && living.hurtTime > 0;
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(hurt));
    }
}
