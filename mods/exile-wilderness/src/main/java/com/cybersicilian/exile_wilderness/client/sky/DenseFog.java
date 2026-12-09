package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Dense fog (#1713): while the camera stands in a biome tagged {@code #exile_wilderness:dense_fog} (the Fogwood), the
 * render fog closes in, starting at a third of the view distance and solid by three quarters of it, eased in and out
 * over a few seconds. The fog's colour is the biome's own (its JSON), which vanilla already blends across the border.
 * Client only, no gameplay effect. Only ever nearer than the fog already there, so the Quiet, act staging, dawn mist
 * and blindness keep their thicker fog.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class DenseFog {
    public static final TagKey<Biome> DENSE_FOG = TagKey.create(Registries.BIOME, ExileWilderness.id("dense_fog"));
    /** Where the fog starts and where it is solid, as fractions of the view distance. */
    static final float START = 1f / 3f, SOLID = 0.75f;
    /** How much of the way to the wanted thickness each tick covers: about three seconds to settle. */
    private static final float EASE = 0.04f;

    private static float was, now;
    private static boolean want;

    private DenseFog() {
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            was = now = 0;
            want = false;
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        if (mc.player.tickCount % 10 == 0) {
            want = level.getBiome(BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition())).is(DENSE_FOG);
        }
        was = now;
        now += ((want ? 1 : 0) - now) * EASE;
        if (!want && now < 0.002f) {
            now = 0;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true)
    static void fog(ViewportEvent.RenderFog event) {
        float m = Mth.lerp((float) event.getPartialTick(), was, now);
        if (m <= 0 || event.getType() != FogType.NONE || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) {
            return;
        }
        float far = event.getFarPlaneDistance();
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), Mth.lerp(m, event.getNearPlaneDistance(), far * START)));
        event.setFarPlaneDistance(Mth.lerp(m, far, far * SOLID));
        event.setCanceled(true);
    }
}
