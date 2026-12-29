package com.cybersicilian.exile_core.hud.client;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Give combat cues room while a boss requests darkness or music. Ordinary progress bars do neither. */
public final class BossFocus {
    private static final int FULL = 40;
    private static volatile int amount;

    private BossFocus() {}

    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            amount = 0;
            return;
        }
        if (mc.isPaused()) return;
        var bars = mc.gui.getBossOverlay();
        // Fade in over half a second, then let the surroundings return over two seconds.
        amount = bars.shouldDarkenScreen() || bars.shouldPlayMusic()
                ? Math.min(FULL, amount + 4) : Math.max(0, amount - 1);
    }

    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        amount = 0;
    }

    public static float ambience(float volume) {
        return volume * (1.0F - 0.4F * amount / FULL);
    }

    public static int weather(int attempts) {
        return attempts <= 1 ? attempts : Math.round(attempts * (1.0F - 0.5F * amount / FULL));
    }

    public static double experienceTrail(double scale) {
        return scale * (1.0 - 0.75 * amount / FULL);
    }
}
