package com.cybersicilian.exile_portals.client;

import com.cybersicilian.exile_portals.window.TurnMath;
import com.cybersicilian.exile_portals.window.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * Draws the windows after solid terrain, at most {@link #MAX_PER_FRAME} a frame, nearest first. Each is one stencil
 * pass: mark the window's visible pixels, clear colour and depth inside them, draw the far mesh there, then seal the
 * window's depth at its plane so nothing local behind the plane draws over it. A window seen through another is not
 * drawn into it: the far box holds blocks only, so there is no recursion. Under Exile Lantern the far mesh is lit by
 * the far world's rules ({@link LanternWindow}, #1601); under a shader pack that can't do that, the near world's rules
 * would light it, so the fallback there is a flat glow (docs/globe.md § Exile Portals).
 */
public final class WindowRenderer {
    static final int MAX_PER_FRAME = 2;
    /** Far fog colour, painted inside the window where the far box has no block. */
    static final float[] FAR_AIR = {0.07F, 0.06F, 0.09F};
    static final float[] GLOW = {0.45F, 0.85F, 1.0F};

    private WindowRenderer() {
    }

    public static void onStage(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS || PortalsClient.shadowPass()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ClientWindows.update();
        Vec3 cam = e.getCamera().getPosition();
        if (ClientCrossing.drawAtHome(e, cam)) return;
        List<ClientWindow> windows = ClientWindows.nearest(cam, MAX_PER_FRAME);
        if (windows.isEmpty()) return;
        boolean shaders = PortalsClient.shadersOn();
        boolean flat = shaders && !LanternWindow.supported();
        Matrix4f mvp = new Matrix4f(e.getProjectionMatrix()).mul(e.getModelViewMatrix());
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        for (ClientWindow cw : windows) {
            Window w = cw.window;
            if (w.depth(cam) <= 0) {
                // The camera dips through the plane a tick or two before the server moves the player: inside the
                // hole it is already on the far side, so the whole view is the far box.
                if (w.covers(cam, 0.3) && w.depth(cam) > -3 && !shaders) {
                    GL11.glClearColor(FAR_AIR[0], FAR_AIR[1], FAR_AIR[2], 1);
                    GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
                    drawFar(e, cw, cam, 0);
                    ClientCrossing.predicted();
                }
                continue; // a window is seen from its front only
            }
            if (flat) glow(mvp, w, cam);
            else stencil(e, cw, mvp, cam, shaders ? LanternWindow.code(w.farLevel()) : 0);
        }
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.enableCull();
    }

    private static void quads(Matrix4f mvp, Window w, Vec3 cam, float r, float g, float b, float a) {
        for (double[] q : w.quads()) {
            float[] c = new float[12];
            for (int i = 0; i < 12; i += 3) {
                c[i] = (float) (q[i] - cam.x);
                c[i + 1] = (float) (q[i + 1] - cam.y);
                c[i + 2] = (float) (q[i + 2] - cam.z);
            }
            Quad.draw(mvp, c, r, g, b, a);
        }
    }

    private static void glow(Matrix4f mvp, Window w, Vec3 cam) {
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        quads(mvp, w, cam, GLOW[0], GLOW[1], GLOW[2], 1);
    }

    /** {@code lantern}: the far world's {@link LanternWindow} code under Exile Lantern, else 0. */
    private static void stencil(RenderLevelStageEvent e, ClientWindow cw, Matrix4f mvp, Vec3 cam, int lantern) {
        Window w = cw.window;
        // 1. The window's visible pixels get stencil 1 (depth-tested against what is drawn, no writes).
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        RenderSystem.stencilMask(0xFF);
        RenderSystem.clearStencil(0);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        RenderSystem.stencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthMask(false);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        quads(mvp, w, cam, 0, 0, 0, 0);
        // 2. Inside it: far air colour, depth to the far plane (glDepthRange pins the quad's depth to 1).
        RenderSystem.stencilMask(0x00);
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        GL11.glDepthRange(1.0, 1.0);
        quads(mvp, w, cam, FAR_AIR[0], FAR_AIR[1], FAR_AIR[2], 1);
        GL11.glDepthRange(0.0, 1.0);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        // 3. The far mesh, carried onto the near side by the window's turn.
        drawFar(e, cw, cam, lantern);
        // 4. Seal: the window's pixels take the plane's depth, so local things behind the plane stay hidden.
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        quads(mvp, w, cam, 0, 0, 0, 0);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        RenderSystem.stencilMask(0xFF);
    }

    /** The far box drawn through {@code cw}: far point q appears at {@code center + turn^-1 (q - farCenter)}. */
    private static void drawFar(RenderLevelStageEvent e, ClientWindow cw, Vec3 cam, int lantern) {
        Window w = cw.window;
        var inv = TurnMath.inverse(w.turn());
        Vec3 ex = TurnMath.apply(inv, new Vec3(1, 0, 0)), ey = TurnMath.apply(inv, new Vec3(0, 1, 0)),
                ez = TurnMath.apply(inv, new Vec3(0, 0, 1));
        Matrix4f base = new Matrix4f(e.getModelViewMatrix())
                .translate((float) (w.center().x - cam.x), (float) (w.center().y - cam.y), (float) (w.center().z - cam.z))
                .mul(new Matrix4f((float) ex.x, (float) ex.y, (float) ex.z, 0, (float) ey.x, (float) ey.y, (float) ey.z, 0,
                        (float) ez.x, (float) ez.y, (float) ez.z, 0, 0, 0, 0, 1));
        drawMesh(cw, base, w.farCenter().scale(-1), e.getProjectionMatrix(), lantern);
    }

    /**
     * Draws a mesh's sections with vanilla's chunk shaders (or a shader pack's, if it swaps them) and the far
     * lightmap. A section's corner lands at {@code base * (shift + corner)}. Drawn where it really is (the crossing's
     * draw at home), so the near world's own rules light it.
     */
    static void drawMesh(ClientWindow cw, Matrix4f base, Vec3 shift, Matrix4f projection) {
        drawMesh(cw, base, shift, projection, 0);
    }

    /** As above; a non-zero {@code lantern} tells Exile Lantern which world's rules light the mesh (#1601). */
    static void drawMesh(ClientWindow cw, Matrix4f base, Vec3 shift, Matrix4f projection, int lantern) {
        Matrix4f mv = new Matrix4f();
        for (RenderType rt : RenderType.chunkBufferLayers()) {
            rt.setupRenderState();
            RenderSystem.setShaderTexture(2, FarLightmap.id(cw.box.open.ambient(), cw.box.open.sky()));
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                if (lantern != 0) LanternWindow.set(shader, lantern);
                if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0F, 0F, 0F);
                for (FarMesh.Section s : cw.mesh.sections()) {
                    VertexBuffer vb = s.layers.get(rt);
                    if (vb == null) continue;
                    mv.set(base).translate((float) (shift.x + s.ox), (float) (shift.y + s.oy), (float) (shift.z + s.oz));
                    vb.bind();
                    vb.drawWithShader(mv, projection, shader);
                }
                if (lantern != 0) LanternWindow.set(shader, 0); // the near terrain drawn next is lit by its own rules
            }
            rt.clearRenderState();
        }
        VertexBuffer.unbind();
    }
}
