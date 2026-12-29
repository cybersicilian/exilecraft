package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;

/** Full-resolution input of WATUT's singleton screen renderer. Its scaled output stays independent. */
public final class CaptureTarget extends MainTarget {
    private static final long KEEP_NS = 10_000_000_000L;
    // Reserve most of the frame for the GUI draw and remaining driver work.
    private static final long GROWTH_BUDGET_NS = 4_000_000L;
    private static CaptureTarget active;
    private int requestedWidth, requestedHeight;
    private long lastCapture, growthNs;
    // Link both transitions at renderer setup, outside the first preview and idle frames.
    private final Runnable expand = () -> super.resize(requestedWidth, requestedHeight, Minecraft.ON_OSX);
    private final Runnable shrink = () -> super.resize(1, 1, Minecraft.ON_OSX);

    public CaptureTarget(int width, int height) {
        super(1, 1);
        requestedWidth = width;
        requestedHeight = height;
    }

    @Override public void resize(int w, int h, boolean clearError) {
        RenderSystem.assertOnRenderThreadOrInit();
        requestedWidth = w;
        requestedHeight = h;
        if (active == this || frameBufferId < 0 || isStencilEnabled()) {
            if (!TargetBindings.resetIfUnchanged(this, w, h, clearError)) super.resize(w, h, clearError);
            return;
        }
        // WATUT repeats this for every PostChain. Leave the same clear state
        // and viewport without rebuilding storage for each chain.
        GlStateManager._enableDepthTest();
        clear(clearError);
        unbindRead();
        GlStateManager._viewport(0, 0, w, h);
    }

    /** Called only from ScreenParticleRenderer.bind, before the input clear and GUI draw. */
    public void prepare() {
        if (requestedWidth != width || requestedHeight != height) {
            long start = System.nanoTime();
            TargetBindings.preserving(expand);
            growthNs = System.nanoTime() - start;
        }
        lastCapture = System.nanoTime();
        active = this;
    }

    // Avoid repeating a slow allocation during this visit. Size changes still
    // follow the mod's normal lifecycle. A disconnect allows another attempt.
    static boolean mayRelease(boolean inWorld, boolean screenOpen, long growthNs) {
        return !inWorld || (!screenOpen && growthNs < GROWTH_BUDGET_NS);
    }

    static void releaseIdle(long now, boolean inWorld, boolean screenOpen) {
        CaptureTarget target = active;
        if (target == null || now - target.lastCapture < KEEP_NS
                || !mayRelease(inWorld, screenOpen, target.growthNs)) return;
        if (target.frameBufferId >= 0) {
            if (TargetBindings.bound(target)) return;
            TargetBindings.preserving(target.shrink);
        }
        active = null;
    }
}
