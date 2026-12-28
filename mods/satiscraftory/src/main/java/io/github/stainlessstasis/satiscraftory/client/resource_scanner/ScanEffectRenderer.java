package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

/**
 * Ported from <a href="https://github.com/MightyPirates/Scannable/blob/1.21.1/common/src/main/java/li/cil/scannable/client/renderer/ScannerRenderer.java">Scannable</a>
 * <p>
 * 1.21.1 port (#1224): a full-screen quad drawn with a {@link ShaderInstance} (registered in
 * {@link ScanEffectShaders}), uniforms set directly. The main target's depth is copied into a private target first, so
 * the pass never samples the depth buffer it is attached to.
 */
public final class ScanEffectRenderer {
    public static final ScanEffectRenderer INSTANCE = new ScanEffectRenderer();

    private long pingStartMillis = -1;
    private Vec3 pingCenter = Vec3.ZERO;
    private @Nullable RenderTarget depthCopy;

    private ScanEffectRenderer() {}

    public void ping(Vec3 center) {
        this.pingStartMillis = System.currentTimeMillis();
        this.pingCenter = center;
    }

    /** Draws the pulse; {@code projection} and {@code modelView} are the level's matrices for this frame. */
    public void render(float scanRange, float scanDurationMillis, Matrix4f projection, Matrix4f modelView, Vec3 camera) {
        if (!ScanPingRadius.isActive(pingStartMillis, scanDurationMillis)) {
            if (depthCopy != null) close();
            return;
        }
        ShaderInstance shader = ScanEffectShaders.scanEffect();
        if (shader == null) return;

        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (depthCopy == null) {
            depthCopy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        } else if (depthCopy.width != main.width || depthCopy.height != main.height) {
            depthCopy.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, depthCopy.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height,
                GL30.GL_DEPTH_BUFFER_BIT, GL30.GL_NEAREST);
        main.bindWrite(false);

        float radius = ScanPingRadius.computeRadius(pingStartMillis, scanDurationMillis, scanRange);
        Matrix4f invViewProj = new Matrix4f(projection).mul(modelView).invert();
        Vec3 c = pingCenter;

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(() -> shader);
        int previousTexture = RenderSystem.getShaderTexture(0);
        RenderSystem.setShaderTexture(0, depthCopy.getDepthTextureId());
        shader.setSampler("DepthTex", depthCopy.getDepthTextureId());
        shader.safeGetUniform("InvViewProjMat").set(invViewProj);
        shader.safeGetUniform("CamPos").set((float) camera.x, (float) camera.y, (float) camera.z);
        shader.safeGetUniform("Center").set((float) c.x, (float) c.y, (float) c.z);
        shader.safeGetUniform("Radius").set(radius);

        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        buf.addVertex(-1, -1, 0);
        buf.addVertex(1, -1, 0);
        buf.addVertex(1, 1, 0);
        buf.addVertex(-1, 1, 0);
        BufferUploader.drawWithShader(buf.buildOrThrow());

        RenderSystem.setShaderTexture(0, previousTexture);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    public Vec3 pingCenter() {
        return pingCenter;
    }

    public void close() {
        pingStartMillis = -1;
        pingCenter = Vec3.ZERO;
        if (depthCopy == null) return;
        // destroyBuffers unbinds both framebuffers and the active texture. Leave the
        // caller's render pass intact, including a shader pack's non-default targets.
        RenderSystem.assertOnRenderThread();
        int read = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL30.glGetInteger(GL30.GL_TEXTURE_BINDING_2D);
        int id = depthCopy.frameBufferId;
        boolean owned = texture == depthCopy.getColorTextureId() || texture == depthCopy.getDepthTextureId();
        depthCopy.destroyBuffers();
        depthCopy = null;
        if (read != id) GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        if (draw != id) GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        if (!owned) GlStateManager._bindTexture(texture);
    }
}
