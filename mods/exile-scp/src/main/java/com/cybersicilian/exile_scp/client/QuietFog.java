package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.quiet.Quiet;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The Quiet's fog: grey, and close. You see a street's length and no further, which is about as far as a Composer
 * sees you; out of the fog it comes at a walk, already looking.
 */
@EventBusSubscriber(modid = ExileScp.MOD_ID, value = Dist.CLIENT)
public final class QuietFog {
    private QuietFog() {}

    /** Where the fog starts and where it is solid, in blocks. */
    static final float NEAR = 2.0F;
    static final float FAR = 22.0F;

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        if (!inQuiet()) return;
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), NEAR));
        event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), FAR));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void colour(ViewportEvent.ComputeFogColor event) {
        if (!inQuiet()) return;
        event.setRed(0.52F);
        event.setGreen(0.53F);
        event.setBlue(0.55F);
    }

    private static boolean inQuiet() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && Quiet.isQuiet(mc.level);
    }
}
