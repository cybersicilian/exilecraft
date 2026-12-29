package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import static org.lwjgl.opengl.GL30C.*;

/** Private post-processing target. Its color is sampled, but its stencil is only tested or written. */
public final class CaveSwapTarget extends TextureTarget {
    private int mask;
    private boolean stencil;

    public CaveSwapTarget(int width, int height, boolean clearError) {
        super(width, height, false, clearError);
    }

    @Override public boolean isStencilEnabled() {
        return stencil;
    }

    @Override public void enableStencil() {
        RenderSystem.assertOnRenderThreadOrInit();
        if (stencil) return;
        attachMask();
        stencil = true;
    }

    @Override public void createBuffers(int width, int height, boolean clearError) {
        super.createBuffers(width, height, clearError);
        if (stencil) attachMask();
    }

    /** A full clear can replace reallocation only for these owners' ordinary private targets. */
    public static boolean resetIfUnchanged(RenderTarget target, int w, int h, boolean clearError) {
        if (w <= 1 || h <= 1 || target.width != w || target.height != h
                || target.viewWidth != w || target.viewHeight != h || target.frameBufferId <= 0
                || (target.getClass() != TextureTarget.class && target.getClass() != CaveSwapTarget.class)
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

    private void attachMask() {
        int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int buffer = glGetInteger(GL_RENDERBUFFER_BINDING);
        boolean complete = false;
        try {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, frameBufferId);
            mask = glGenRenderbuffers();
            glBindRenderbuffer(GL_RENDERBUFFER, mask);
            glRenderbufferStorage(GL_RENDERBUFFER, GL_STENCIL_INDEX8, width, height);
            glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_STENCIL_ATTACHMENT, GL_RENDERBUFFER, mask);
            // Some drivers require packed depth/stencil. No pass samples the depth component.
            if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) {
                glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH24_STENCIL8, width, height);
                glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_DEPTH_STENCIL_ATTACHMENT, GL_RENDERBUFFER, mask);
                if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE)
                    throw new IllegalStateException("Incomplete cave stencil framebuffer");
            }
            complete = true;
        } finally {
            if (!complete) destroyBuffers();
            glBindRenderbuffer(GL_RENDERBUFFER, buffer);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
        }
    }

    @Override public void destroyBuffers() {
        super.destroyBuffers();
        if (mask != 0) {
            glDeleteRenderbuffers(mask);
            mask = 0;
        }
    }
}
