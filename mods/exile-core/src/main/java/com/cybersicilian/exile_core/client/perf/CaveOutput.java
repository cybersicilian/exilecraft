package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;

/** Private output. A reload group owns one never-published spare until the first request. */
public final class CaveOutput extends TextureTarget implements CavePostChain.Output {
    public static boolean enabled() {
        return Boolean.getBoolean("exilecraft.experiment.warmCaves")
                && (Boolean.getBoolean("exilecraft.compact") || Boolean.getBoolean("exilecraft.experiment.shared"));
    }

    public static final class Batch {
        private int owners;
        private CaveOutput spare;
        private boolean claimed;

        private void prepare(int w, int h, boolean stencil) {
            if (claimed || w <= 1 || h <= 1) return;
            if (spare != null && spare.isStencilEnabled() != stencil) release();
            if (spare == null) {
                spare = new CaveOutput();
                spare.setClearColor(0, 0, 0, 0);
                if (stencil) spare.enableStencil();
            }
            if (spare.width != w || spare.height != h)
                TargetBindings.preserving(() -> spare.resize(w, h, Minecraft.ON_OSX));
        }

        private void release() {
            if (spare != null) {
                spare.destroyBuffers();
                spare = null;
            }
        }
    }

    private Batch batch;
    private int requestedWidth, requestedHeight;
    private boolean active;

    public CaveOutput() {
        super(1, 1, true, Minecraft.ON_OSX);
    }

    public void join(Batch group) {
        batch = group;
        group.owners++;
    }

    public boolean hold(int w, int h) {
        if (batch == null || active) return false;
        requestedWidth = w;
        requestedHeight = h;
        batch.prepare(w, h, isStencilEnabled());
        return true;
    }

    public boolean reset(int w, int h, boolean clear) {
        return TargetBindings.resetIfUnchanged(this, w, h, clear);
    }


    @Override public void activate() {
        if (batch == null || active || requestedWidth == 0) return;
        TargetBindings.preserving(this::claim);
        active = true;
    }

    private void claim() {
        var fresh = batch.spare;
        if (fresh == null || fresh.width != requestedWidth || fresh.height != requestedHeight
                || fresh.isStencilEnabled() != isStencilEnabled()) {
            resize(requestedWidth, requestedHeight, Minecraft.ON_OSX);
            return;
        }
        // Dispose the placeholder through the normal mod hooks. Move the entire
        // unused framebuffer once, before the registry returns it to a caller.
        destroyBuffers();
        frameBufferId = fresh.frameBufferId;
        colorTextureId = fresh.colorTextureId;
        depthBufferId = fresh.depthBufferId;
        width = viewWidth = fresh.width;
        height = viewHeight = fresh.height;
        filterMode = fresh.filterMode;
        fresh.frameBufferId = fresh.colorTextureId = fresh.depthBufferId = -1;
        batch.spare = null;
        batch.claimed = true;
    }

    @Override public void leave() {
        if (batch != null && --batch.owners == 0) batch.release();
        batch = null;
    }
}
