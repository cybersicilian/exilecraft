package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile.rules.weather.Rainbow;
import com.cybersicilian.exile_core.sky.client.ClientSky;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.RainSync;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * The rainbow (#1784, {@link Rainbow}): a bow of light 42° round the point opposite the local sun, drawn on the sky behind
 * the land while the rain that just passed is still falling away from the sun. Nothing is drawn, or worked out, otherwise.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class RainbowClient {
    static final ResourceLocation TEXTURE = ExileWilderness.id("textures/environment/rainbow.png");
    private static final float DISTANCE = 100f;
    private static final int STEPS = 96;
    private static final float BRIGHTEST = 0.34f;

    private RainbowClient() {
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        double since = RainSync.secondsSince();
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (since < 0 || since > Rainbow.GONE || level == null || level.dimension() != Level.OVERWORLD) {
            return;
        }
        Sky.View view = ClientSky.view(level);
        if (view == null) {
            view = Sky.vanillaView(level.getDayTime());
        }
        Dir sun = view.sun().unit();
        float strength = (float) Rainbow.strength(since, sun.y()) * (1 - level.getRainLevel(1f) * 0.8f) * BRIGHTEST;
        if (strength <= 0.004f) {
            return;
        }
        bow(event.getModelViewMatrix(), sun.scale(-1), strength);
    }

    private static void bow(Matrix4f pose, Dir centre, float strength) {
        // Two directions square to the antisolar point: the bow's circle runs round them.
        Dir side = centre.cross(Dir.UP);
        side = side.length() < 1e-6 ? new Dir(1, 0, 0) : side.unit();
        Dir over = side.cross(centre).unit();
        double inner = Math.toRadians(Rainbow.RADIUS - Rainbow.WIDTH / 2), outer = Math.toRadians(Rainbow.RADIUS + Rainbow.WIDTH / 2);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i <= STEPS; i++) {
            double a = Math.PI * 2 * i / STEPS;
            Dir out = side.scale(Math.cos(a)).plus(over.scale(Math.sin(a)));
            point(b, pose, centre, out, inner, 1f, strength);
            point(b, pose, centre, out, outer, 0f, strength);
        }
        MeshData mesh = b.build();
        if (mesh == null) {
            return;
        }
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TEXTURE);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void point(BufferBuilder b, Matrix4f pose, Dir centre, Dir out, double angle, float v, float strength) {
        Dir d = centre.scale(Math.cos(angle)).plus(out.scale(Math.sin(angle)));
        // The bow's feet fade into the horizon's haze, and nothing is drawn below it.
        float foot = (float) Math.max(0, Math.min(1, (d.y() + 0.03) / 0.12));
        b.addVertex(pose, (float) d.x() * DISTANCE, (float) d.y() * DISTANCE, (float) d.z() * DISTANCE)
                .setUv(0.5f, v).setColor(1f, 1f, 1f, strength * foot);
    }
}
