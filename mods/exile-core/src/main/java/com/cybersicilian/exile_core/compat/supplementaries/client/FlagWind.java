package com.cybersicilian.exile_core.compat.supplementaries.client;

import com.cybersicilian.exile.rules.weather.Flutter;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The one wind every flag in sight flies in: {@link Sky#breeze} at the player, asked twice a second and eased in, and
 * the wave's phase run on by it. Keeping the phase here, not working it out from the clock, is what lets the wind rise
 * without the cloth jumping, and it spares each flag a wind lookup of its own.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class FlagWind {
    private static final int ASK_TICKS = 10;
    private static final double EASE = 0.04, LAP = 2 * Math.PI;

    private static double target = Flutter.LEAST, strength = Flutter.LEAST, phase, step;
    private static int ticks;

    private FlagWind() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (ticks++ % ASK_TICKS == 0) target = Flutter.strength(Sky.breeze(mc.level, mc.player.blockPosition()));
        strength += (target - strength) * EASE;
        phase = (phase + step) % LAP;
        step = Flutter.speed(strength);
    }

    static double strength() { return strength; }

    static double phase(float partialTick) { return phase + step * partialTick; }
}
