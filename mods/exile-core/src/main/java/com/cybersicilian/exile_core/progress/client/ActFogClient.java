package com.cybersicilian.exile_core.progress.client;

import com.cybersicilian.exile.rules.ActStaging;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Act staging's fog (#774, {@link ActStaging}): in the overworld, in open air, the terrain and sky fog close in at
 * the act's share of the full view, so the view widens act by act. The full view is the render distance, or Distant
 * Horizons' LOD distance when DH draws farther (Ian, 2026-12-10, #3153): then the act fog is DH's own far fog drawn
 * nearer ({@link ActFogDh}), and vanilla terrain is fogged only if the act's edge falls inside it. Only ever nearer
 * than vanilla's, so water, lava, blindness and other mods' thicker fog win.
 */
public final class ActFogClient {
    private ActFogClient() {}

    private static boolean dh;
    /** What DH was last told: null before the first word, so the first tick always tells it. */
    private static Boolean dhFogForced;

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ActFogClient::onFog);
        dh = ModList.get().isLoaded("distanthorizons");
        if (dh) NeoForge.EVENT_BUS.addListener(ActFogClient::onTick);
    }

    /** The act's share of the full view while its fog is in (overworld), else 1. */
    private static double fraction(Minecraft mc) {
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return 1.0;
        return ActStaging.fogFraction(ActCardClient.current());
    }

    /** DH's LOD distance in blocks while it draws, else 0. */
    private static int lodBlocks() { return dh ? ActFogDh.lodBlocks() : 0; }

    /** The act fog's far edge in blocks, or a negative number while it isn't in. */
    private static double edge(Minecraft mc) {
        double fraction = fraction(mc);
        if (fraction >= 1.0) return -1.0;
        return fraction * Math.max(mc.gameRenderer.getRenderDistance(), lodBlocks());
    }

    /** What DH's far fog distances are multiplied by this frame: the act's edge over DH's distance, or 1. */
    static float dhFogScale() {
        Minecraft mc = Minecraft.getInstance();
        double edge = edge(mc);
        int lod = lodBlocks();
        if (edge < 0 || lod <= 0) return 1.0F;
        return (float) Math.min(1.0, edge / lod);
    }

    /** While the act fog is in, DH's fog is held on, so its far terrain can't show past the act's edge. */
    private static void onTick(ClientTickEvent.Post e) {
        boolean force = fraction(Minecraft.getInstance()) < 1.0;
        if (dhFogForced != null && dhFogForced == force) return;
        if (ActFogDh.forceFog(force)) dhFogForced = force;
    }

    private static void onFog(ViewportEvent.RenderFog e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getType() != FogType.NONE) return;
        if (e.getMode() != FogRenderer.FogMode.FOG_TERRAIN && e.getMode() != FogRenderer.FogMode.FOG_SKY) return;
        double edge = edge(mc);
        if (edge < 0 || edge >= e.getFarPlaneDistance()) return;
        float far = (float) edge;
        e.setFarPlaneDistance(far);
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), far - Mth.clamp(far / 10.0F, 4.0F, 64.0F)));
        e.setCanceled(true);
    }
}
