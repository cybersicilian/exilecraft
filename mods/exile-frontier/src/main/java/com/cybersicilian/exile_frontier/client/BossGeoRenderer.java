package com.cybersicilian.exile_frontier.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * How Frontier draws a GeckoLib boss or its parts: the model at the size it was built, its {@code *_glowmask.png}
 * full bright over it (molten seams, star glass), and see-through texels drawn see-through, so a storm glass shows
 * the storm inside. A boss dies by its own death clip, so vanilla's sideways topple and red death tint are left
 * out: it tints red only while hurt. A parted boss also shows its damage cracks ({@link BossCracks}). Each boss brings
 * only its {@link GeoModel} and shadow.
 */
public class BossGeoRenderer<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
    public BossGeoRenderer(EntityRendererProvider.Context context, GeoModel<T> model, float shadow) {
        super(context, model);
        this.shadowRadius = shadow;
        addRenderLayer(new BossCracks.Layer<>(this));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    /** While {@link BossCracks} draws: each bone's colour from its own and its parent's ({@link #renderRecursively}). */
    @Nullable CrackPass crackPass;

    interface CrackPass {
        int colour(GeoBone bone, int inherited);
    }

    @Override
    public void renderRecursively(PoseStack pose, T animatable, GeoBone bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, boolean isReRender, float partial, int light, int overlay, int colour) {
        CrackPass pass = crackPass;
        if (isReRender && pass != null) colour = pass.colour(bone, colour); // a bone's damage rides in its alpha
        super.renderRecursively(pose, animatable, bone, type, buffers, buffer, isReRender, partial, light, overlay, colour);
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
