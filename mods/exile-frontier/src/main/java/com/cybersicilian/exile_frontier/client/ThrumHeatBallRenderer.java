package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrumHeatBallEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * A heat ball's shell (#2651, #2652): a translucent, full-bright orange sphere of bees round its victim's middle that
 * swells and fades on the swarm's beat; the ball's own heat particles stay its loose bees. The texture is the curtain's placeholder bee speckle, scrolled so the shell churns,
 * until the ball's own art (#2659).
 */
public class ThrumHeatBallRenderer extends EntityRenderer<ThrumHeatBallEntity> {
    private static final ResourceLocation TEXTURE = ExileFrontier.id("textures/entity/thrum_curtain.png");
    /** The shell's colour and alpha range: deep orange, half to two-thirds opaque. */
    private static final int RGB = 0xFF7A2A, ALPHA_LOW = 0x70, ALPHA_HIGH = 0xA8;
    /** Rings and segments of the sphere, the beat in ticks, and how far it swells (of its radius). */
    private static final int RINGS = 8, SEGMENTS = 12;
    private static final float BEAT = 16.0F, SWELL = 0.08F, CHURN = 0.015F;

    public ThrumHeatBallRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(ThrumHeatBallEntity ball) {
        return TEXTURE;
    }

    @Override
    public void render(ThrumHeatBallEntity ball, float yaw, float partial, PoseStack pose, MultiBufferSource buffers,
            int light) {
        float time = ball.tickCount + partial;
        float beat = 0.5F + 0.5F * Mth.sin(time * Mth.TWO_PI / BEAT);
        float radius = ThrumHeatBallEntity.RADIUS * (1.0F + SWELL * beat);
        int alpha = Mth.lerpInt(beat, ALPHA_LOW, ALPHA_HIGH);
        int colour = alpha << 24 | RGB;
        float churn = time * CHURN;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        pose.pushPose();
        pose.translate(0.0F, ThrumHeatBallEntity.RADIUS, 0.0F); // its box starts at the bottom of the sphere
        PoseStack.Pose at = pose.last();
        for (int ring = 0; ring < RINGS; ring++) {
            float b0 = Mth.PI * ring / RINGS, b1 = Mth.PI * (ring + 1) / RINGS;
            for (int seg = 0; seg < SEGMENTS; seg++) {
                float a0 = Mth.TWO_PI * seg / SEGMENTS, a1 = Mth.TWO_PI * (seg + 1) / SEGMENTS;
                float u0 = (float) seg / SEGMENTS * 2.0F + churn, u1 = (float) (seg + 1) / SEGMENTS * 2.0F + churn;
                float v0 = (float) ring / RINGS + churn, v1 = (float) (ring + 1) / RINGS + churn;
                vertex(vc, at, radius, a0, b0, u0, v0, colour);
                vertex(vc, at, radius, a0, b1, u0, v1, colour);
                vertex(vc, at, radius, a1, b1, u1, v1, colour);
                vertex(vc, at, radius, a1, b0, u1, v0, colour);
            }
        }
        pose.popPose();
        super.render(ball, yaw, partial, pose, buffers, light);
    }

    /** One point on the sphere at azimuth {@code a} and polar angle {@code b}; its normal points out. */
    private static void vertex(VertexConsumer vc, PoseStack.Pose at, float radius, float a, float b, float u, float v,
            int colour) {
        float nx = Mth.sin(b) * Mth.cos(a), ny = Mth.cos(b), nz = Mth.sin(b) * Mth.sin(a);
        vc.addVertex(at, nx * radius, ny * radius, nz * radius).setColor(colour).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(at, nx, ny, nz);
    }
}
