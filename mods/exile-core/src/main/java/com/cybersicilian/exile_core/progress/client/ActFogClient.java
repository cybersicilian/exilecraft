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
 * the act's share of the render distance, so the view widens act by act. Only ever nearer than vanilla's, so water,
 * lava, blindness and other mods' thicker fog win. While the fog is in, Distant Horizons' far terrain is hidden
 * ({@link ActFogDh}): it lies past the fog, so it must not show through it.
 */
public final class ActFogClient {
    private ActFogClient() {}

    /** What DH was last told: null before the first word, so the first tick always tells it. */
    private static Boolean farHidden;

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ActFogClient::onFog);
        if (ModList.get().isLoaded("distanthorizons")) NeoForge.EVENT_BUS.addListener(ActFogClient::onTick);
    }

    private static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        boolean hide = mc.level != null && mc.level.dimension() == Level.OVERWORLD
            && ActStaging.fogFraction(ActCardClient.current()) < 1.0;
        if (farHidden != null && farHidden == hide) return;
        if (ActFogDh.hideFarTerrain(hide)) farHidden = hide;
    }

    private static void onFog(ViewportEvent.RenderFog e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD || e.getType() != FogType.NONE) return;
        if (e.getMode() != FogRenderer.FogMode.FOG_TERRAIN && e.getMode() != FogRenderer.FogMode.FOG_SKY) return;
        double fraction = ActStaging.fogFraction(ActCardClient.current());
        if (fraction >= 1.0) return;
        float far = (float) Math.min(e.getFarPlaneDistance(), mc.gameRenderer.getRenderDistance() * fraction);
        if (far >= e.getFarPlaneDistance()) return;
        e.setFarPlaneDistance(far);
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), far - Mth.clamp(far / 10.0F, 4.0F, 64.0F)));
        e.setCanceled(true);
    }
}
