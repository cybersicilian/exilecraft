package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;

/** The join background and its fade overlap. Wait for quiet gameplay before disposing either. */
public final class TransitionStorage {
    private static final long QUIET_NS = 3_000_000_000L;
    private static BooleanSupplier screenshot;
    private static Blur blur;
    private static long since;

    private TransitionStorage() {}

    /** Return false while the fade still needs the texture. */
    public static void screenshot(BooleanSupplier release) {
        screenshot = release;
        // Restore storage while the mod uploads the next background, before its first visible draw.
        if (blur != null) blur.prepare();
        since = 0;
    }

    public static void endFrame(long now, boolean playing) {
        boolean allocated = blur != null && blur.frameBufferId >= 0;
        if (!allocated && screenshot == null) return;
        if (!playing || since == 0) {
            since = playing ? now : 0;
            return;
        }
        if (now - since < QUIET_NS) return;
        if (screenshot != null) {
            if (!screenshot.getAsBoolean()) return;
            screenshot = null;
            // A texture release can stall the driver. Dispose at most one large
            // texture per frame, even if both have reached the quiet period.
            if (allocated) return;
        }
        if (allocated) {
            if (TargetBindings.bound(blur)) return;
            TargetBindings.preserving(blur.release);
        }
        since = 0;
    }

    /** Reuse the singleton's input between shader registrations. Never touch a foreign target. */
    public static final class Blur extends TextureTarget {
        private final Runnable release = super::destroyBuffers;
        private int wantedWidth, wantedHeight;
        private final Runnable restore = () -> super.resize(wantedWidth, wantedHeight, Minecraft.ON_OSX);

        public Blur(int width, int height, boolean clear) {
            super(width, height, false, clear);
            blur = this;
            since = 0;
        }

        @Override public void resize(int width, int height, boolean clear) {
            // Dispatch back through this guard if idle cleanup wins a race with a queued resize.
            if (!RenderSystem.isOnRenderThreadOrInit()) {
                RenderSystem.recordRenderCall(() -> resize(width, height, clear));
                return;
            }
            // The superclass constructor calls resize before any size is recorded.
            boolean initial = wantedWidth == 0;
            wantedWidth = width;
            wantedHeight = height;
            if (!initial && frameBufferId < 0) return;
            if (!TargetBindings.resetIfUnchanged(this, width, height, clear))
                super.resize(width, height, clear);
        }

        public void prepare() {
            if (frameBufferId < 0) {
                TargetBindings.preserving(restore);
            }
            since = 0;
        }
    }
}
