package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.Minecraft;

import static org.lwjgl.opengl.GL30C.*;

/** Lodestone's late-world depth sampler. Render-thread only. */
public final class SceneDepthTarget extends TextureTarget {
    private boolean ready, active;

    public SceneDepthTarget(boolean clearError) {
        super(1, 1, true, clearError);
        ready = true;
    }

    @Override public void resize(int width, int height, boolean clearError) {
        // NeoForge also resizes when it enables stencil. Keep the flag and
        // use the current main size when the first shader actually samples it.
        if (active || frameBufferId < 0) super.resize(width, height, clearError);
    }

    @Override public void copyDepthFrom(RenderTarget source) {
        if (active) {
            super.copyDepthFrom(source);
        } else {
            // The pinned handler always supplies the main framebuffer and
            // rebinds it for drawing immediately afterwards.
            GlStateManager._glBindFramebuffer(GL_FRAMEBUFFER, 0);
        }
    }

    @Override public int getDepthTextureId() {
        if (ready && !active && frameBufferId >= 0) TargetBindings.initialize(this::activate);
        return super.getDepthTextureId();
    }

    private void activate() {
        var main = Minecraft.getInstance().getMainRenderTarget();
        active = true;
        resize(main.width, main.height, Minecraft.ON_OSX);
        // The empty-frame copy was skipped. Fill the very first sample too.
        super.copyDepthFrom(main);
    }

    @Override public void createBuffers(int width, int height, boolean clearError) {
        if (!active || width <= 0 || height <= 0) {
            super.createBuffers(width, height, clearError);
            return;
        }

        // Keep NeoForge's texture parameters and stencil attachments, including
        // separate stencil mode. Only grow depth, even during the first draw.
        super.createBuffers(1, 1, clearError);
        GlStateManager._glBindFramebuffer(GL_FRAMEBUFFER, frameBufferId);
        glDrawBuffer(GL_NONE);
        glReadBuffer(GL_NONE);
        GlStateManager._glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, 0, 0);
        GlStateManager._bindTexture(depthBufferId);
        if (isStencilEnabled()) {
            GlStateManager._texImage2D(GL_TEXTURE_2D, 0, GL_DEPTH32F_STENCIL8, width, height, 0,
                    GL_DEPTH_STENCIL, GL_FLOAT_32_UNSIGNED_INT_24_8_REV, null);
        } else {
            GlStateManager._texImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT, width, height, 0,
                    GL_DEPTH_COMPONENT, GL_FLOAT, null);
        }
        boolean complete = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_WIDTH) == width
                && glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_HEIGHT) == height
                && GlStateManager.glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE;
        unbindRead();
        if (!complete) {
            destroyBuffers();
            super.createBuffers(width, height, clearError);
            return;
        }
        TextureUtil.releaseTextureId(colorTextureId);
        colorTextureId = -1;
        this.width = viewWidth = width;
        this.height = viewHeight = height;
        clear(clearError);
    }
}
