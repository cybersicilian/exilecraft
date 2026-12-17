package com.cybersicilian.exile_core.progress.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/**
 * Asks Distant Horizons which far terrain it holds round the camera ({@link HorizonCover}), for {@link FogCover}.
 * Limited to the single-player Overworld; elsewhere nothing is known and the view stays open. The DH data API can
 * wait for disk, so never call it from the render or tick thread. One outstanding read batch, no queue. Only loaded
 * when DH is.
 */
final class DhCoverage {
    private static HorizonCover coverage = new HorizonCover();
    private static CompletableFuture<int[]> pending;
    private static Object level;
    private static long next;
    private static int x, z;
    private static int[] sectors;

    private DhCoverage() {}

    /** What is known of the far terrain by sector, or null where it can't be asked. */
    static int[] tick(Minecraft mc, int lod) {
        long now = Util.getMillis();
        var pos = mc.level == null ? null : mc.gameRenderer.getMainCamera().getBlockPosition();
        // A new world or a teleport: nothing is known there, so every sector starts closed.
        if (mc.level != level || pos == null || Math.abs(pos.getX() - x) > 128 || Math.abs(pos.getZ() - z) > 128) {
            level = mc.level;
            coverage = new HorizonCover();
            next = 0;
            sectors = HorizonCover.closed();
        }
        if (pos == null || mc.level.dimension() != Level.OVERWORLD || !mc.hasSingleplayerServer()
                || lod <= mc.gameRenderer.getRenderDistance() || DhApi.Delayed.terrainRepo == null
                || DhApi.Delayed.worldProxy == null) return null;
        x = pos.getX();
        z = pos.getZ();
        if ((pending != null && !pending.isDone()) || now < next) return sectors;
        next = now + 1000;
        IDhApiLevelWrapper wrapper;
        try {
            wrapper = DhApi.Delayed.worldProxy.getSinglePlayerLevel();
        } catch (IllegalStateException transitioning) {
            return sectors;
        }
        if (wrapper == null) return sectors;
        Object wrapped = wrapper.getWrappedMcObject();
        if (wrapped != level && (!(wrapped instanceof Level world) || world.dimension() != Level.OVERWORLD)) return sectors;
        var repo = DhApi.Delayed.terrainRepo;
        HorizonCover current = coverage;
        int[] previous = sectors;
        int view = (int) mc.gameRenderer.getRenderDistance();
        int bx = x, bz = z;
        float yaw = mc.gameRenderer.getMainCamera().getYRot();
        pending = CompletableFuture.supplyAsync(() -> {
            try (var cache = repo.createSoftCache()) {
                return current.sweep(bx, bz, yaw, view, lod, now, previous, (sx, sz) -> {
                    var data = repo.getColumnDataAtBlockPos(wrapper, sx, sz, cache);
                    if (data.success) return data.payload != null && data.payload.length > 0;
                    // 3.4.1 reports absent sections as failures too. An unrelated
                    // error must not permanently turn a player's view into fog.
                    if (data.message != null && data.message.startsWith("Unable to find/generate any data")) return false;
                    return null;
                });
            }
        }, Util.backgroundExecutor());
        pending.whenCompleteAsync((result, error) -> {
            // A slow disk read can finish after a teleport or a settings change.
            // Never apply its sectors to the replacement view.
            if (error != null || current != coverage || mc.level != level
                    || view != (int) mc.gameRenderer.getRenderDistance() || lod != ActFogDh.lodBlocks()) return;
            sectors = result;
        }, mc);
        return sectors;
    }
}
