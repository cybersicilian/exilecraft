package com.cybersicilian.exile_frontier.reach.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Act 10's broken Overworld sky (#2379; docs/progression/eldritch-end.md, docs/sky.md): once the Selenarch has fallen,
 * draws jagged pale-violet sky cracks across the dome, wrong drifting stars, and the second moving light (the Hollow
 * Star drawing light out) in {@link RenderLevelStageEvent.Stage#AFTER_SKY}.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, value = Dist.CLIENT)
public final class BrokenSkyRenderer {
    private static volatile boolean broken;

    private BrokenSkyRenderer() {}

    public static void setBroken(boolean active) {
        broken = active;
    }

    public static boolean isBroken() {
        return broken;
    }

    @SubscribeEvent
    static void renderSky(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || !broken) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;

        float time = (mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false));
        Matrix4f pose = new Matrix4f(event.getModelViewMatrix());

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        drawCracks(buf, pose, time);
        drawWrongStars(buf, pose, time);
        drawHollowLight(buf, pose, time);
        BufferUploader.drawWithShader(buf.buildOrThrow());

        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void drawCracks(BufferBuilder buf, Matrix4f pose, float time) {
        float pulse = 0.65F + 0.15F * (float) Math.sin(time * 0.04F);
        float[][] rays = {
                {0.0F, 92.0F, 0.0F, 42.0F, 72.0F, 18.0F},
                {0.0F, 92.0F, 0.0F, -36.0F, 75.0F, 28.0F},
                {0.0F, 92.0F, 0.0F, 15.0F, 70.0F, -48.0F},
                {0.0F, 92.0F, 0.0F, -44.0F, 68.0F, -22.0F},
                {15.0F, 70.0F, -48.0F, 52.0F, 52.0F, -64.0F}
        };
        for (float[] r : rays) {
            ribbon(buf, pose, r[0], r[1], r[2], r[3], r[4], r[5], 0.9F, 0.78F, 0.64F, 1.0F, pulse);
        }
    }

    private static void drawWrongStars(BufferBuilder buf, Matrix4f pose, float time) {
        float drift = time * 0.0015F;
        for (int i = 0; i < 24; i++) {
            double theta = i * 2.399963 + drift * ((i & 1) == 0 ? 1.0 : -0.7);
            double phi = 0.35 + (i % 6) * 0.16;
            float dist = 88.0F;
            float x = (float) (dist * Math.cos(phi) * Math.cos(theta));
            float y = (float) (dist * Math.sin(phi));
            float z = (float) (dist * Math.cos(phi) * Math.sin(theta));
            float alpha = 0.45F + 0.35F * (float) Math.sin(time * 0.07F + i * 1.3F);
            quad(buf, pose, x, y, z, 0.65F, 0.92F, 0.86F, 1.0F, alpha);
        }
    }

    /** The second moving light: the Hollow Star's pale ring and dark core drifting across the dome. */
    private static void drawHollowLight(BufferBuilder buf, Matrix4f pose, float time) {
        double orbit = time * 0.00045;
        float dist = 84.0F;
        float cx = (float) (dist * Math.cos(orbit) * 0.7);
        float cy = (float) (dist * (0.55 + 0.25 * Math.sin(orbit * 0.6)));
        float cz = (float) (dist * Math.sin(orbit) * 0.7);
        float halo = 0.55F + 0.2F * (float) Math.sin(time * 0.05F);
        quad(buf, pose, cx, cy, cz, 5.2F, 0.76F, 0.68F, 0.96F, halo);
        quad(buf, pose, cx * 0.99F, cy * 0.99F, cz * 0.99F, 2.8F, 0.04F, 0.02F, 0.08F, 0.95F);
    }

    private static void ribbon(BufferBuilder buf, Matrix4f pose,
                               float x0, float y0, float z0, float x1, float y1, float z1,
                               float halfWidth, float r, float g, float b, float a) {
        buf.addVertex(pose, x0 - halfWidth, y0, z0).setColor(r, g, b, a);
        buf.addVertex(pose, x0 + halfWidth, y0, z0).setColor(r, g, b, a);
        buf.addVertex(pose, x1 + halfWidth, y1, z1).setColor(r, g, b, a * 0.25F);
        buf.addVertex(pose, x1 - halfWidth, y1, z1).setColor(r, g, b, a * 0.25F);
    }

    private static void quad(BufferBuilder buf, Matrix4f pose,
                             float x, float y, float z, float s,
                             float r, float g, float b, float a) {
        buf.addVertex(pose, x - s, y, z - s).setColor(r, g, b, a);
        buf.addVertex(pose, x + s, y, z - s).setColor(r, g, b, a);
        buf.addVertex(pose, x + s, y, z + s).setColor(r, g, b, a);
        buf.addVertex(pose, x - s, y, z + s).setColor(r, g, b, a);
    }
}
