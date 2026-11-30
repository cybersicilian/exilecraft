package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import net.minecraft.world.phys.Vec3;

/**
 * Ported from <a href="https://github.com/MightyPirates/Scannable/blob/1.21.1/common/src/main/java/li/cil/scannable/client/renderer/ScannerRenderer.java">Scannable</a>
 * <p>
 * 1.21.1 port (FORK.md): upstream draws the scan pulse with a 26.1 {@code RenderPipeline} (a full-screen triangle,
 * {@code shaders/core/scan_effect.fsh} reading the depth texture through a uniform buffer). None of that API exists
 * in 1.21.1. TODO(#1141): draw it with a {@code ShaderInstance} registered in {@code RegisterShadersEvent}, the way
 * Scannable's own 1.21.1 branch does, with the shader's uniforms (inverse view-projection, camera, centre, radius)
 * set directly. Until then the ping keeps its timing and the HUD still lists the results; only the pulse is missing.
 */
public final class ScanEffectRenderer {
    public static final ScanEffectRenderer INSTANCE = new ScanEffectRenderer();

    private long pingStartMillis = -1;
    private Vec3 pingCenter = Vec3.ZERO;

    private ScanEffectRenderer() {}

    public void ping(Vec3 center) {
        this.pingStartMillis = System.currentTimeMillis();
        this.pingCenter = center;
    }

    public void render(float scanRange, float scanDurationMillis) {
        if (!ScanPingRadius.isActive(pingStartMillis, scanDurationMillis)) return;
        // TODO(#1141): the pulse at ScanPingRadius.computeRadius(pingStartMillis, scanDurationMillis, scanRange)
        // around pingCenter; see the class comment.
    }

    public Vec3 pingCenter() {
        return pingCenter;
    }

    public void close() {}
}
