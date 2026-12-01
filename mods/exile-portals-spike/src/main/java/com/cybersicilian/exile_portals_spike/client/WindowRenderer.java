package com.cybersicilian.exile_portals_spike.client;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Draws the window after solid terrain. STENCIL (the #1572 design): mark the window's visible pixels in the
 * stencil, clear colour and depth inside them, draw the far mesh there, then seal the window's depth at its plane so
 * nothing local behind the plane draws over it later. GLOW: a flat emissive quad, the no-shader fallback. OVERLAY:
 * the unshaded fallback ({@link Overlay}), marked at the last world stage and pasted after the pack's final pass.
 */
public final class WindowRenderer {
    public enum Mode { OFF, STENCIL, GLOW, OVERLAY }

    public static Mode mode = Mode.STENCIL;
    /** Far fog colour, painted inside the window where the far box has no block. */
    static final float[] FAR_AIR = {0.07F, 0.06F, 0.09F};
    private static String lastTarget = "";

    private WindowRenderer() {}

    public static void onStage(RenderLevelStageEvent e) {
        boolean solid = e.getStage() == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS;
        boolean last = e.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER;
        if (!(solid || last) || SpikeClient.shadowPass()) return;
        Minecraft mc = Minecraft.getInstance();
        if (solid && Crossing.drawAtHome(e)) return;
        FarMesh mesh = FarBoxes.mesh();
        FarBox box = FarBoxes.box;
        if (mode == Mode.OFF || mesh == null || box == null || mc.level == null || mc.level.dimension() == box.open.farDim()) return;
        if ((mode == Mode.OVERLAY) != last) return;
        Vec3 cam = e.getCamera().getPosition();
        Vec3 c = box.open.nearCenter();
        if (cam.y <= c.y) {
            // The client's camera can dip through the plane a tick or two before the server moves the player: inside
            // the hole's column it is already on the far side, so the whole view is the far box.
            boolean inColumn = Math.abs(cam.x - c.x) < box.open.width() / 2.0 + 0.3 && Math.abs(cam.z - c.z) < box.open.depth() / 2.0 + 0.3
                    && c.y - cam.y < 3;
            if (inColumn && mode == Mode.STENCIL) {
                GL11.glClearColor(FAR_AIR[0], FAR_AIR[1], FAR_AIR[2], 1);
                GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
                Vec3 off = c.subtract(box.open.farCenter()).subtract(cam);
                drawMesh(e, mesh, box, (float) (mesh.originX + off.x), (float) (mesh.originY + off.y), (float) (mesh.originZ + off.z));
                Crossing.predictedFrames++;
            }
            return; // a floor window is seen from above only
        }
        GpuTimer.begin();
        long t0 = System.nanoTime();
        Matrix4f mvp = new Matrix4f(e.getProjectionMatrix()).mul(e.getModelViewMatrix());
        float hw = box.open.width() / 2F, hd = box.open.depth() / 2F;
        float x0 = (float) (c.x - hw - cam.x), x1 = (float) (c.x + hw - cam.x);
        float z0 = (float) (c.z - hd - cam.z), z1 = (float) (c.z + hd - cam.z), y = (float) (c.y - cam.y);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        if (mode == Mode.OVERLAY) {
            Vec3 off = c.subtract(box.open.farCenter()).subtract(cam);
            Overlay.mark(mvp, mesh, box, x0, z0, x1, z1, y,
                    (float) (mesh.originX + off.x), (float) (mesh.originY + off.y), (float) (mesh.originZ + off.z));
        } else if (mode == Mode.GLOW) {
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RawQuad.floor(mvp, x0, z0, x1, z1, y, 0.45F, 0.85F, 1.0F, 1.0F);
        } else {
            stencil(e, mesh, box, mvp, cam, x0, z0, x1, z1, y);
        }
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.enableCull();
        SpikeClient.cpuNanos += System.nanoTime() - t0;
        GpuTimer.end();
    }

    private static void stencil(RenderLevelStageEvent e, FarMesh mesh, FarBox box, Matrix4f mvp, Vec3 cam,
                                float x0, float z0, float x1, float z1, float y) {
        logTarget();
        // 1. The window's visible pixels get stencil 1 (depth-tested against what is already drawn, no writes).
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        RenderSystem.stencilMask(0xFF);
        RenderSystem.clearStencil(0);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        RenderSystem.stencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthMask(false);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RawQuad.floor(mvp, x0, z0, x1, z1, y, 0, 0, 0, 0);
        // 2. Inside it: far air colour, depth to the far plane (glDepthRange pins the quad's depth to 1).
        RenderSystem.stencilMask(0x00);
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        GL11.glDepthRange(1.0, 1.0);
        RawQuad.floor(mvp, x0, z0, x1, z1, y, FAR_AIR[0], FAR_AIR[1], FAR_AIR[2], 1);
        GL11.glDepthRange(0.0, 1.0);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        // 3. The far mesh, translated so the far centre lands on the near centre (Turn.NONE).
        Vec3 off = box.open.nearCenter().subtract(box.open.farCenter()).subtract(cam);
        drawMesh(e, mesh, box, (float) (mesh.originX + off.x), (float) (mesh.originY + off.y), (float) (mesh.originZ + off.z));
        // 4. Seal: the window's pixels take the plane's depth, so local things behind the plane stay hidden.
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RawQuad.floor(mvp, x0, z0, x1, z1, y, 0, 0, 0, 0);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        RenderSystem.stencilMask(0xFF);
    }

    /** Draws the mesh's layers with vanilla's chunk shaders (or a shader pack's, if it swaps them) and the far lightmap. */
    static void drawMesh(RenderLevelStageEvent e, FarMesh mesh, FarBox box, float ox, float oy, float oz) {
        for (Map.Entry<RenderType, VertexBuffer> l : mesh.layers.entrySet()) {
            RenderType rt = l.getKey();
            rt.setupRenderState();
            RenderSystem.setShaderTexture(2, FarLightmap.id(box.open.ambient(), box.open.skyLight()));
            ShaderInstance shader = RenderSystem.getShader();
            if (shader == null) continue;
            Matrix4f mv = new Matrix4f(e.getModelViewMatrix());
            if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(ox, oy, oz);
            else mv.translate(ox, oy, oz);
            l.getValue().bind();
            l.getValue().drawWithShader(mv, e.getProjectionMatrix(), shader);
            if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0F, 0F, 0F);
            rt.clearRenderState();
        }
        VertexBuffer.unbind();
    }

    /** Logs, when it changes, the bound framebuffer and whether it has a stencil attachment (Iris binds its own). */
    private static void logTarget() {
        int fb = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        int type = fb == 0 ? -1 : GL30.glGetFramebufferAttachmentParameteri(GL30.GL_FRAMEBUFFER, GL30.GL_STENCIL_ATTACHMENT,
                GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE);
        int bits = fb == 0 ? -1 : GL30.glGetFramebufferAttachmentParameteri(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL30.GL_FRAMEBUFFER_ATTACHMENT_STENCIL_SIZE);
        String s = "fb " + fb + " (main " + Minecraft.getInstance().getMainRenderTarget().frameBufferId + ") stencil attachment type "
                + type + ", stencil bits on depth attachment " + bits + ", shaders " + SpikeClient.shadersOn();
        if (!s.equals(lastTarget)) {
            lastTarget = s;
            SpikeClient.targetInfo = s;
            ExilePortalsSpike.LOG.info("portalspike: drawing into {}", s);
        }
        GlStateManager._getError();
    }
}
