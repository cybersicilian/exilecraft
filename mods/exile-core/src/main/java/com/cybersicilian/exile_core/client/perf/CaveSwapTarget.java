package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.TextureTarget;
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
