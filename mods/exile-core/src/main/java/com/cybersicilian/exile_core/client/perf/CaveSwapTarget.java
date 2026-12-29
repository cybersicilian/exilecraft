package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.opengl.GL30C.*;

/** Private post-processing target. Its color is sampled, but its stencil is only tested or written. */
public final class CaveSwapTarget extends TextureTarget implements CavePostChain.Scratch {
    // Only the bundled chains use this class. Each writes swap before the
    // first read and finishes its last read before returning to the renderer.
    private record Size(GLCapabilities context, int width, int height) {}
    private static final Map<Size, Color> colors = new HashMap<>();

    private static final class Color implements Pass {
        final Size size;
        final int id;
        int users = 1;
        int filter = GL_NEAREST;
        boolean drawing;

        Color(Size size, int id) {
            this.size = size;
            this.id = id;
        }

        @Override public void close() {
            drawing = false;
        }
    }

    private Color color;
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
        RenderSystem.assertOnRenderThreadOrInit();
        // Leave constructor and menu placeholders private. Minecraft creates
        // the first full image with its normal RGBA8 parameters.
        if (width <= 1 || height <= 1) {
            super.createBuffers(width, height, clearError);
        } else {
            Size size = new Size(GL.getCapabilities(), width, height);
            Color existing = colors.get(size);
            if (existing == null || existing.drawing) {
                super.createBuffers(width, height, clearError);
                if (existing == null) {
                    color = new Color(size, colorTextureId);
                    colors.put(size, color);
                }
            } else {
                color = existing;
                color.users++;
                this.width = viewWidth = width;
                this.height = viewHeight = height;
                frameBufferId = GlStateManager.glGenFramebuffers();
                try {
                    attachColor(color.id);
                    setFilterMode(GL_NEAREST);
                    clear(clearError);
                    unbindRead();
                } catch (RuntimeException | Error failure) {
                    destroyBuffers();
                    throw failure;
                }
            }
        }
        if (stencil) attachMask();
    }

    private void attachColor(int texture) {
        colorTextureId = texture;
        GlStateManager._glBindFramebuffer(GL_FRAMEBUFFER, frameBufferId);
        GlStateManager._glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture, 0);
        checkStatus();
    }

    @Override public void setFilterMode(int mode) {
        // RenderTarget caches the last filter per target. The driver stores
        // it on the texture, which may have been used by a different chain.
        if (color != null && colorTextureId == color.id) {
            filterMode = color.filter;
            super.setFilterMode(mode);
            color.filter = filterMode;
        } else super.setFilterMode(mode);
    }

    @Override public Pass beginPasses() {
        if (color == null) return null;
        if (color.drawing) return new Nested();
        setFilterMode(filterMode);
        color.drawing = true;
        return color;
    }

    // Only a nested chain needs a temporary image. Capture the previous
    // attachment per call so recursive draws also restore in reverse order.
    private final class Nested implements Pass {
        private final int previous = colorTextureId;
        private final int filter = filterMode;
        private TextureTarget temporary;

        Nested() {
            TargetBindings.preserving(() -> {
                temporary = new TextureTarget(width, height, false, false);
                try {
                    attachColor(temporary.getColorTextureId());
                    filterMode = GL_NEAREST;
                } catch (RuntimeException | Error failure) {
                    restore();
                    throw failure;
                }
            });
        }

        @Override public void close() {
            TargetBindings.preserving(this::restore);
        }

        private void restore() {
            try {
                attachColor(previous);
                filterMode = filter;
            } finally {
                temporary.destroyBuffers();
            }
        }
    }

    @Override public void clear(boolean clearError) {
        if (color == null || colorTextureId != color.id) {
            super.clear(clearError);
            return;
        }
        // A clipped pass can sample beyond its own edges. Clear all scratch
        // pixels first, restoring the caller's clipping and masks for drawing.
        try (var stack = MemoryStack.stackPush()) {
            var channels = stack.malloc(4);
            glGetBooleanv(GL_COLOR_WRITEMASK, channels);
            boolean masked = channels.getInt(0) != 0x01010101;
            boolean clip = glIsEnabled(GL_SCISSOR_TEST);
            if (masked) glColorMask(true,true,true,true);
            if (clip) glDisable(GL_SCISSOR_TEST);
            try {
                super.clear(clearError);
            } finally {
                if (clip) glEnable(GL_SCISSOR_TEST);
                if (masked) glColorMask(channels.get(0)!=0, channels.get(1)!=0, channels.get(2)!=0, channels.get(3)!=0);
            }
        }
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
        RenderSystem.assertOnRenderThreadOrInit();
        if (color != null) {
            // Any holder can leave first. The last lets Minecraft release the texture.
            if (--color.users == 0) colors.remove(color.size);
            else colorTextureId = -1;
            color = null;
        }
        super.destroyBuffers();
        if (mask != 0) {
            glDeleteRenderbuffers(mask);
            mask = 0;
        }
    }
}
