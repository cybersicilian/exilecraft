package com.cybersicilian.exile_core.progress.client;

import com.cybersicilian.exile.rules.ActStaging;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Act staging's fog (#774, {@link ActStaging}): in the overworld, in open air, the far fog closes in at the act's
 * share of Distant Horizons' LOD distance, so the far view widens act by act: it is DH's own far fog drawn nearer
 * ({@link ActFogDh}, Ian, 2026-12-10, #3153). It never closes in on loaded terrain (Ian, 2026-12-14): the act's edge is
 * held at the render distance or beyond, so without DH, or with DH no farther than the render distance, there is no
 * act fog at all. Only ever nearer than vanilla's, so water, lava, blindness and other mods' thicker fog win.
 *
 * <p>The one fog that does reach loaded terrain is {@link FogCover}'s (Ian, 2026-12-17): where nothing is drawn beyond
 * the loaded chunks, the fog ends a chunk and a half inside them, in every dimension, so a chunk never loads in clear
 * view. The nearer of the two edges is drawn.
 *
 * <p>Any fog nearer than the render distance, ours or another mod's (the cloud deck's 18 blocks, dense fog), is read
 * after every other listener has set it ({@link #seen}), and DH follows it: its far fog is drawn in to the same edge,
 * and Minecraft's own fog, which DH switches off by default, is held on while it lasts, so terrain and LODs both
 * vanish into it (Ian, 2026-12-11: smeared sheets and far slabs seen from inside the cloud).
 */
public final class ActFogClient {
    private ActFogClient() {}

    private static boolean dh;
    /** What DH was last told: null before the first word, so the first tick always tells it. */
    private static Boolean dhFogForced;
    /** Same for Minecraft's own fog under DH. */
    private static Boolean vanillaFogForced;
    /** The terrain fog's far edge as every listener left it last frame, in blocks; infinite when none was set. */
    private static float start;
    private static boolean cylinder;
    private static float seen = Float.POSITIVE_INFINITY;

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ActFogClient::onFog);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ActFogClient::onFogSet);
        dh = ModList.get().isLoaded("distanthorizons");
        NeoForge.EVENT_BUS.addListener(ActFogClient::onTick);
    }

    /** The act's share of the full view while its fog is in (overworld), else 1. */
    private static double fraction(Minecraft mc) {
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return 1.0;
        return ActStaging.fogFraction(ActCardClient.current());
    }

    /** DH's LOD distance in blocks while it draws, else 0. */
    private static int lodBlocks() { return dh ? ActFogDh.lodBlocks() : 0; }

    /**
     * The act fog's own far edge in blocks, or a negative number while it isn't in. Never nearer than the render
     * distance (Ian, 2026-12-14: "the fog is way too intense"): loaded terrain always shows to vanilla's own fog, and
     * the act only trims how far Distant Horizons' far terrain reaches.
     */
    private static double actEdge(Minecraft mc) {
        double fraction = fraction(mc);
        if (fraction >= 1.0) return -1.0;
        float view = mc.gameRenderer.getRenderDistance();
        int lod = lodBlocks();
        return lod > view ? Math.max(view, fraction * lod) : -1.0;
    }

    /** Exile Lantern draws its own distant terrain. Zero leaves its horizon open. */
    public static float shaderActEdge() {
        return (float) Math.max(0, actEdge(Minecraft.getInstance()));
    }

    /** The nearer of the act's edge and {@link FogCover}'s, or a negative number while neither is in. */
    private static double edge(Minecraft mc) {
        double edge = actEdge(mc);
        float cover = FogCover.edge();
        return !Float.isInfinite(cover) && (edge < 0 || cover < edge) ? cover : edge;
    }

    /** A fog nearer than the render distance, in blocks, or a negative number while there is none. */
    private static double near(Minecraft mc) {
        return seen < mc.gameRenderer.getRenderDistance() - 0.5F ? seen : -1.0;
    }

    /**
     * What DH's far fog distances are multiplied by this frame: the nearest of the act's edge and any nearer fog
     * ({@link #near}), over DH's distance, or 1.
     */
    static float dhFogScale() {
        Minecraft mc = Minecraft.getInstance();
        int lod = lodBlocks();
        if (lod <= 0) return 1.0F;
        double edge = edge(mc), near = near(mc);
        if (near >= 0 && (edge < 0 || near < edge)) edge = near;
        if (edge < 0) return 1.0F;
        return (float) Math.min(1.0, edge / lod);
    }

    /**
     * While the act fog or a nearer fog is in, DH's fog is held on, so its far terrain can't show past the edge; while
     * a nearer fog is in, Minecraft's fog is held on too, or DH would draw the near terrain unfogged. {@link FogCover}
     * is kept here, with or without DH.
     */
    private static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        int lod = lodBlocks();
        FogCover.tick(mc, lod, dh ? DhCoverage.tick(mc, lod) : null);
        if (!dh) return;
        boolean near = mc.level != null && near(mc) >= 0;
        boolean force = near || lod > mc.gameRenderer.getRenderDistance() && fraction(mc) < 1.0 || FogCover.edge() < lod;
        if ((dhFogForced == null || dhFogForced != force) && ActFogDh.forceFog(force)) dhFogForced = force;
        if ((vanillaFogForced == null || vanillaFogForced != near) && ActFogDh.forceVanillaFog(near)) vanillaFogForced = near;
    }

    /** Reads the terrain fog after every listener, cancelled or not, has had its say. */
    private static void onFogSet(ViewportEvent.RenderFog e) {
        if (e.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
        start = e.getNearPlaneDistance();
        cylinder = e.getFogShape()==com.mojang.blaze3d.shaders.FogShape.CYLINDER;
        seen = e.getType() == FogType.NONE ? e.getFarPlaneDistance() : Float.POSITIVE_INFINITY;
    }

    static boolean hasNearFog() { return near(Minecraft.getInstance()) >= 0; }
    static float nearStart() { return start; }
    static boolean cylindrical() { return cylinder; }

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
