package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The Scintillant Sands' eternal twilight, as the camera sees it: while you stand in the Sands the sky, stars, light
 * and fog all read as the last moments of dusk, whatever the clock says. It eases in and out over three seconds at
 * the biome's edge. Only the look changes; the day still turns for spawning, crops and sleep.
 */
@EventBusSubscriber(modid = com.cybersicilian.exile_frontier.ExileFrontier.MOD_ID, value = Dist.CLIENT)
public final class SandsTwilight {
    /** Time of day held in the Sands: the sun on the horizon, the first stars out. */
    static final float DUSK = 0.258F;
    private static final float STEP = 1.0F / 60;
    private static float blend, last;

    private SandsTwilight() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        last = blend;
        boolean in = mc.level != null && mc.getCameraEntity() != null
                && mc.level.getBiome(mc.getCameraEntity().blockPosition()).is(FrontierBiomes.SCINTILLANT_SANDS);
        blend = Mth.clamp(blend + (in ? STEP : -STEP), 0, 1);
    }

    /** The time of day to show, given the real one. */
    public static float apply(float real, float partialTick) {
        float b = Mth.lerp(partialTick, last, blend);
        if (b <= 0) {
            return real;
        }
        float eased = b * b * (3 - 2 * b);
        float delta = DUSK - real; // the short way round the clock
        delta -= Math.round(delta);
        return real + delta * eased;
    }
}
