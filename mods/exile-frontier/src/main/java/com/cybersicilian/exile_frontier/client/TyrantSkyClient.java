package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The black sky of the Arc Tyrant's Crown Charge, on the client (docs/bosses/18-arc-tyrant.md; #3453): while a Tyrant
 * within {@link #NEAR} blocks is charging its crown ({@link ArcTyrantEntity#dark}), the fog and the horizon fade to
 * black over a second, and come back as fast when it ends. The server sends the storm that darkens the sky dome
 * ({@code TyrantSky}). Not compiled.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, value = Dist.CLIENT)
public final class TyrantSkyClient {
    private static final double NEAR = 64.0;
    private static final float STEP = 0.05F, LEFT = 0.06F;
    /** How black the sky is, 0 to 1. */
    private static float black;

    private TyrantSkyClient() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean dark = false;
        if (mc.level != null && mc.player != null) {
            for (ArcTyrantEntity tyrant : mc.level.getEntitiesOfClass(ArcTyrantEntity.class, mc.player.getBoundingBox().inflate(NEAR))) {
                if (tyrant.isAlive() && tyrant.dark()) dark = true;
            }
        }
        black = Math.max(0.0F, Math.min(1.0F, black + (dark ? STEP : -STEP)));
    }

    @SubscribeEvent
    public static void colour(ViewportEvent.ComputeFogColor event) {
        if (black <= 0.0F) return;
        float keep = 1.0F - black * (1.0F - LEFT);
        event.setRed(event.getRed() * keep);
        event.setGreen(event.getGreen() * keep);
        event.setBlue(event.getBlue() * keep);
    }
}
