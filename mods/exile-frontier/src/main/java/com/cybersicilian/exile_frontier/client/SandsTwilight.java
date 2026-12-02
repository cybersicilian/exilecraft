package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_core.sky.client.ClientSky;
import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The Scintillant Sands' eternal twilight, as the camera sees it: while you stand in the Sands the sky, stars, light
 * and fog all read as the last moments of dusk, whatever the clock says. The whole sky turns until the sun sits just
 * under the horizon where it stands (Exile Core's {@link ClientSky} hold, docs/sky.md), easing in and out over three
 * seconds at the biome's edge. Only the look changes; the day still turns for spawning, crops and sleep.
 */
@EventBusSubscriber(modid = com.cybersicilian.exile_frontier.ExileFrontier.MOD_ID, value = Dist.CLIENT)
public final class SandsTwilight {
    /** The sun's height held in the Sands: on the horizon, the first stars out (vanilla's time of day 0.258). */
    static final double DUSK_ALTITUDE = -2.9;
    private static final float STEP = 1.0F / 60;
    private static float blend, last;

    /** Registered with Exile Core's client sky at client setup. */
    public static final ClientSky.Hold HOLD = new ClientSky.Hold() {
        @Override
        public double blend(float partialTick) {
            float b = Mth.lerp(partialTick, last, blend);
            return b <= 0 ? 0 : b * b * (3 - 2 * b);
        }

        @Override
        public double altitude() {
            return DUSK_ALTITUDE;
        }
    };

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
}
