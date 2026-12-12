package com.cybersicilian.exile_frontier.reach.client;

import com.cybersicilian.exile_core.progress.client.ActCardClient;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Act 10's sky breaks (#2379; eldritch-end.md, Light: "a second light in the sky that moves"): from Act 10, in the
 * overworld, jagged cracks of pale violet light run across the upper sky, and a second light, the Hollow Star drawing
 * the light out, crosses the sky once every {@link #LAP} ticks on its own tilted path. Drawn just after the sky and
 * behind everything else, as flat coloured geometry: a stand-in until the look pass gives the cracks drawn art.
 *
 * <p>The cracks are fixed in the world's directions (they don't turn with the sun), laid out once from a fixed seed so
 * every player sees the same broken sky.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, value = Dist.CLIENT)
public final class BrokenSky {
    /** From this act the sky is broken. */
    static final int ACT = 10;
    /** How far out the sky is drawn, in blocks (inside the nearest far plane, two chunks). */
    static final float R = 90f;
    static final int CRACKS = 9, LAP = 12_000;
    static final long SEED = 2379L;
    /** Crack colour (ARGB): a hot violet core over a wide faint glow. */
    static final int CORE = 0xE0F2E6FF, GLOW = 0x40B080FF;
    static final int STAR = 0xF0FFF4E0, HALO = 0x50FFE0A0;

    private static @Nullable VertexBuffer cracks, star;

    private BrokenSky() {}

    @SubscribeEvent
    static void onStage(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD || ActCardClient.current() < ACT) return;
        if (cracks == null) cracks = upload(crackMesh());
        if (star == null) star = upload(starMesh());
        if (cracks == null || star == null) return;
        float t = (mc.level.getGameTime() % LAP + e.getPartialTick().getGameTimeDeltaPartialTick(false)) / LAP;
        Matrix4f view = new Matrix4f(e.getModelViewMatrix());
        Matrix4f along = new Matrix4f(view).rotateX(0.45f).rotateZ((float) (t * Math.PI * 2));
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);   // light adds
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        draw(cracks, view, e.getProjectionMatrix());
        draw(star, along, e.getProjectionMatrix());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void draw(VertexBuffer mesh, Matrix4f view, Matrix4f projection) {
        mesh.bind();
        mesh.drawWithShader(view, projection, GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();
    }

    private static @Nullable VertexBuffer upload(@Nullable MeshData data) {
        if (data == null) return null;
        VertexBuffer mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind();
        mesh.upload(data);
        VertexBuffer.unbind();
        return mesh;
    }

    /** Each crack: a random walk over the upper sky, a wide glow strip under a thin core, sometimes forking. */
    static @Nullable MeshData crackMesh() {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Random random = new Random(SEED);
        for (int c = 0; c < CRACKS; c++) {
            double yaw = random.nextDouble() * Math.PI * 2, pitch = 0.25 + random.nextDouble() * 1.0;
            walk(b, random, yaw, pitch, 10 + random.nextInt(8), 1.0f, true);
        }
        return b.build();
    }

    private static void walk(BufferBuilder b, Random random, double yaw, double pitch, int steps, float width, boolean fork) {
        double heading = random.nextDouble() * Math.PI * 2;
        Vector3f from = dir(yaw, pitch);
        for (int i = 0; i < steps; i++) {
            heading += (random.nextDouble() - 0.5) * 1.4;
            yaw += Math.cos(heading) * 0.07;
            pitch = Math.max(0.12, Math.min(1.45, pitch + Math.sin(heading) * 0.07));
            Vector3f to = dir(yaw, pitch);
            float w = width * (1f - 0.6f * i / steps);
            strip(b, from, to, w * 2.2f, GLOW);
            strip(b, from, to, w * 0.5f, CORE);
            if (fork && random.nextInt(5) == 0) walk(b, random, yaw, pitch, 3 + random.nextInt(4), w * 0.6f, false);
            from = to;
        }
    }

    /** A flat strip from {@code a} to {@code b} (unit directions), {@code width} blocks wide, facing the viewer. */
    private static void strip(BufferBuilder buf, Vector3f a, Vector3f b, float width, int argb) {
        Vector3f pa = new Vector3f(a).mul(R), pb = new Vector3f(b).mul(R);
        Vector3f side = new Vector3f(pb).sub(pa).cross(a);
        if (side.lengthSquared() < 1e-6f) return;
        side.normalize().mul(width / 2f);
        vertex(buf, new Vector3f(pa).sub(side), argb);
        vertex(buf, new Vector3f(pa).add(side), argb);
        vertex(buf, new Vector3f(pb).add(side), argb);
        vertex(buf, new Vector3f(pb).sub(side), argb);
    }

    /** The second light: a bright square over a wider halo, out along +y before its path turns it. */
    static @Nullable MeshData starMesh() {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        square(b, 9f, HALO);
        square(b, 3f, STAR);
        return b.build();
    }

    private static void square(BufferBuilder b, float half, int argb) {
        vertex(b, new Vector3f(-half, R, -half), argb);
        vertex(b, new Vector3f(half, R, -half), argb);
        vertex(b, new Vector3f(half, R, half), argb);
        vertex(b, new Vector3f(-half, R, half), argb);
    }

    private static void vertex(BufferBuilder b, Vector3f p, int argb) {
        b.addVertex(p.x, p.y, p.z).setColor(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24);
    }

    /** The unit direction at {@code yaw} round the horizon and {@code pitch} above it. */
    static Vector3f dir(double yaw, double pitch) {
        double h = Math.cos(pitch);
        return new Vector3f((float) (Math.cos(yaw) * h), (float) Math.sin(pitch), (float) (Math.sin(yaw) * h));
    }
}
