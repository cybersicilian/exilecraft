package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.TravelSpeed;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Measures the local player's travel speed each tick for {@link TravelSpeed} (#2607): the distance moved since the last
 * tick, times 20, eased over about a second so a bump or a teleport doesn't spike it (a jump of more than 100 blocks in
 * a tick, a portal or a respawn, resets it).
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class TravelSpeedClient {
    private static final double EASE = 0.1, TELEPORT = 100;
    private static Vec3 last;
    private static double eased;

    private TravelSpeedClient() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Player player = Minecraft.getInstance().player;
        if (player == null) { last = null; eased = 0; TravelSpeed.set(0); return; }
        Vec3 now = player.position();
        if (last != null) {
            double step = now.distanceTo(last);
            if (step > TELEPORT) eased = 0;
            else eased += (step * 20 - eased) * EASE;
        }
        last = now;
        TravelSpeed.set(eased);
    }
}
