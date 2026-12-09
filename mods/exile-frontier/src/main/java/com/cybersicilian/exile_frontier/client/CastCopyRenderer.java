package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.CastCopyProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * The Foundry Keeper's cast copy as its own projectile (docs/bosses/06 § Attacks: "a glowing copy of the target's held
 * item"; Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles"): the copied item in the round,
 * not vanilla's flat thrown sprite, cast in glowing scorchsteel (its colours pulled toward white-hot orange, full
 * bright) and tumbling end over end down its line of flight as a thrown blade does.
 */
public class CastCopyRenderer extends EntityRenderer<CastCopyProjectile> {
    private static final float SCALE = 1.25F;
    /** Degrees it turns end over end a tick. */
    private static final float TUMBLE = 40.0F;
    /** The heat it glows with, and how much of the item's own colour shows through it. */
    private static final int HOT_R = 255, HOT_G = 168, HOT_B = 72;
    private static final float OWN = 0.45F;
    private final ItemRenderer items;

    public CastCopyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemRenderer();
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(CastCopyProjectile cast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.0F, cast.getBbHeight() / 2.0F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partial, cast.yRotO, cast.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partial, cast.xRotO, cast.getXRot())));
        pose.mulPose(Axis.XP.rotationDegrees((cast.tickCount + partial) * TUMBLE));
        pose.scale(SCALE, SCALE, SCALE);
        items.renderStatic(cast.getItem(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                pose, type -> new Hot(buffers.getBuffer(type)), cast.level(), cast.getId());
        pose.popPose();
        super.render(cast, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CastCopyProjectile cast) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    /** Passes every vertex on with its colour pulled toward the heat. */
    private record Hot(VertexConsumer to) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            to.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            to.setColor(heat(r, HOT_R), heat(g, HOT_G), heat(b, HOT_B), a);
            return this;
        }

        private static int heat(int own, int hot) {
            return Math.round(own * OWN + hot * (1.0F - OWN));
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            to.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            to.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            to.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            to.setNormal(x, y, z);
            return this;
        }
    }
}
