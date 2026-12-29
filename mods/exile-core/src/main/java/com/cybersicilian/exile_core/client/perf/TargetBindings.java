package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import static org.lwjgl.opengl.GL32C.*;

/** Scope the state touched by RenderTarget.resize when allocation occurs inside a draw. */
public final class TargetBindings {
    private TargetBindings() {}

    static boolean bound(RenderTarget target) {
        RenderSystem.assertOnRenderThread();
        int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
        return glGetInteger(GL_READ_FRAMEBUFFER_BINDING) == target.frameBufferId
                || glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) == target.frameBufferId
                || texture == target.getColorTextureId() || texture == target.getDepthTextureId();
    }

    /** Only for known private targets whose resize normally clears every pixel. */
    static boolean resetIfUnchanged(RenderTarget target, int w, int h, boolean clearError) {
        if (w <= 1 || h <= 1 || target.width != w || target.height != h
                || target.viewWidth != w || target.viewHeight != h || target.frameBufferId <= 0
                || !RenderSystem.isOnRenderThread()) return false;

        // A masked clear could leave previous pixels behind. Preserve the original resize there.
        if (glIsEnabled(GL_SCISSOR_TEST) || !glGetBoolean(GL_DEPTH_WRITEMASK)
                || (target.isStencilEnabled() && (glGetInteger(GL_STENCIL_WRITEMASK) & 255) != 255)) return false;
        int[] channels = new int[4];
        glGetIntegerv(GL_COLOR_WRITEMASK, channels);
        for (int enabled : channels) if (enabled == 0) return false;

        // Mirror RenderTarget._resize and createBuffers, including their outgoing bindings.
        GlStateManager._enableDepthTest();
        target.setFilterMode(GL_NEAREST);
        if (target.isStencilEnabled()) {
            target.bindWrite(false);
            glClearBufferiv(GL_STENCIL, 0, new int[4]);
        }
        target.clear(clearError);
        target.unbindRead();
        return true;
    }

    /** Veil additionally binds a renderbuffer while creating its lighting depth attachment. */
    public static void initialize(Runnable create) {
        int renderbuffer = glGetInteger(GL_RENDERBUFFER_BINDING);
        try {
            preserving(create);
        } finally {
            glBindRenderbuffer(GL_RENDERBUFFER, renderbuffer);
        }
    }

    static void preserving(Runnable resize) {
        RenderSystem.assertOnRenderThread();
        int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = glGetInteger(GL_TEXTURE_BINDING_2D), unpack = glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        boolean depth = glIsEnabled(GL_DEPTH_TEST), depthWrite = glGetBoolean(GL_DEPTH_WRITEMASK);
        boolean scissor = glIsEnabled(GL_SCISSOR_TEST);
        double clearDepth = glGetDouble(GL_DEPTH_CLEAR_VALUE);
        int[] viewport = new int[4], mask = new int[4];
        float[] color = new float[4];
        glGetIntegerv(GL_VIEWPORT, viewport);
        glGetIntegerv(GL_COLOR_WRITEMASK, mask);
        glGetFloatv(GL_COLOR_CLEAR_VALUE, color);
        try {
            // Clear the entire new attachment even if the current pass clips or masks writes.
            if (scissor) GlStateManager._disableScissorTest();
            if (unpack != 0) glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
            GlStateManager._colorMask(true, true, true, true);
            GlStateManager._depthMask(true);
            resize.run();
        } finally {
            GlStateManager._glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
            GlStateManager._bindTexture(texture);
            if (unpack != 0) glBindBuffer(GL_PIXEL_UNPACK_BUFFER, unpack);
            GlStateManager._viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GlStateManager._clearColor(color[0], color[1], color[2], color[3]);
            GlStateManager._clearDepth(clearDepth);
            GlStateManager._depthMask(depthWrite);
            GlStateManager._colorMask(mask[0] != 0, mask[1] != 0, mask[2] != 0, mask[3] != 0);
            if (!depth) GlStateManager._disableDepthTest();
            if (scissor) GlStateManager._enableScissorTest();
        }
    }
}
