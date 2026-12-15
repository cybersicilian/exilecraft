package com.cybersicilian.exile_core.progress.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/** Limited to the single-player Overworld. The DH data API can wait for disk, so
 * never call it from the render or tick thread. One outstanding read batch, no queue. */
final class DhCoverage {
    private static HorizonCover coverage = new HorizonCover();
    private static CompletableFuture<Integer> pending;
    private static Object level;
    private static long next, expires;
    private static int x, z;
    private static float yaw, edge = Float.POSITIVE_INFINITY;

    private DhCoverage() {}

    static void tick(Minecraft mc, int lod) {
        long now = Util.getMillis();
        if (mc.level != level) {
            level = mc.level;
            coverage = new HorizonCover();
            next = 0;
            edge = Float.POSITIVE_INFINITY;
        }
        if (level==null || mc.level.dimension()!=Level.OVERWORLD || !mc.hasSingleplayerServer()
                || lod<=mc.gameRenderer.getRenderDistance() || DhApi.Delayed.terrainRepo==null
                || DhApi.Delayed.worldProxy==null) {
            edge = Float.POSITIVE_INFINITY;
            return;
        }
        var camera = mc.gameRenderer.getMainCamera();
        var pos = camera.getBlockPosition();
        float angle = camera.getYRot();
        if (now>=expires || Math.abs(pos.getX()-x)>48 || Math.abs(pos.getZ()-z)>48
                || Math.abs(net.minecraft.util.Mth.wrapDegrees(angle-yaw))>50) edge = Float.POSITIVE_INFINITY;
        if (pending!=null && !pending.isDone()) return;
        if (now<next) return;
        next = now+1500;
        IDhApiLevelWrapper wrapper;
        try {
            wrapper = DhApi.Delayed.worldProxy.getSinglePlayerLevel();
        } catch (IllegalStateException transitioning) {
            return;
        }
        if (wrapper==null) return;
        Object wrapped = wrapper.getWrappedMcObject();
        if (wrapped!=level && (!(wrapped instanceof Level world) || world.dimension()!=Level.OVERWORLD)) return;
        var repo = DhApi.Delayed.terrainRepo;
        HorizonCover current = coverage;
        int view = (int)mc.gameRenderer.getRenderDistance();
        int bx=pos.getX(), bz=pos.getZ();
        pending = CompletableFuture.supplyAsync(() -> {
            try (var cache=repo.createSoftCache()) {
                return current.distance(bx,bz,angle,view,lod,now,(sx,sz) -> {
                    var data=repo.getColumnDataAtBlockPos(wrapper,sx,sz,cache);
                    if (data.success) return data.payload!=null && data.payload.length>0;
                    // 3.4.1 reports absent sections as failures too. An unrelated
                    // error must not permanently turn a player's view into fog.
                    if (data.message!=null && data.message.startsWith("Unable to find/generate any data")) return false;
                    return null;
                });
            }
        }, Util.backgroundExecutor());
        pending.whenCompleteAsync((result,error) -> {
            // A slow disk read can finish after a teleport, camera turn or
            // settings change. Never apply its edge to the replacement view.
            if (current!=coverage || mc.level!=level || Util.getMillis()>=now+3000
                    || view!=(int)mc.gameRenderer.getRenderDistance() || lod!=ActFogDh.lodBlocks()) return;
            var eye=mc.gameRenderer.getMainCamera();
            if (Math.abs(eye.getBlockPosition().getX()-bx)>48 || Math.abs(eye.getBlockPosition().getZ()-bz)>48
                    || Math.abs(net.minecraft.util.Mth.wrapDegrees(angle-eye.getYRot()))>50) return;
            expires=now+3000;
            x=bx;
            z=bz;
            yaw=angle;
            edge=error==null && result<lod ? result : Float.POSITIVE_INFINITY;
        },mc);
    }

    static float edge() {
        return edge;
    }
}
