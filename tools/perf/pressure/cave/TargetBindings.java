package com.cybersicilian.exile_core.client.perf;
import com.mojang.blaze3d.pipeline.RenderTarget;

final class TargetBindings {
    static RenderTarget active;
    static boolean bound(RenderTarget target) { return target == active; }
    static void preserving(Runnable action) { action.run(); }
}
