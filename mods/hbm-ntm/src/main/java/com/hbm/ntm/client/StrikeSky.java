package com.hbm.ntm.client;

import com.hbm.ntm.nuke.NukeDevice;
import com.hbm.ntm.nuke.StrikeGlow;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The sky after a strike (#3412): each {@link StrikeGlow} pulls the fog colour, which is also the horizon and the clear
 * sky's edge, towards a burning orange. Full for the first two seconds, then fading over the mushroom cloud's life; full
 * at ground zero, nothing at the flash's reach. Works at any distance the flash is sent, with or without the cloud.
 */
public final class StrikeSky {
    /** Ticks a glow lasts (the cloud's 40 s) and stays at full strength. */
    static final int LIFETIME = 800, PEAK = 40;
    /** The tint at full strength, and how much of the fog it takes. */
    static final float R = 1f, G = 0.42f, B = 0.19f, MAX = 0.75f;

    private record Glow(StrikeGlow glow, ClientLevel level, long start) {}

    private static final List<Glow> GLOWS = new ArrayList<>();

    private StrikeSky() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(StrikeSky::fog);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> GLOWS.clear());
    }

    public static void add(StrikeGlow glow) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) GLOWS.add(new Glow(glow, level, level.getGameTime()));
    }

    private static void fog(ViewportEvent.ComputeFogColor e) {
        if (GLOWS.isEmpty()) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        GLOWS.removeIf(g -> g.level != level || now - g.start > LIFETIME);
        Vec3 eye = e.getCamera().getPosition();
        float k = 0;
        for (Glow g : GLOWS) k = Math.max(k, strength(g, now + (float) e.getPartialTick(), eye));
        if (k <= 0) return;
        e.setRed(Mth.lerp(k, e.getRed(), R));
        e.setGreen(Mth.lerp(k, e.getGreen(), G));
        e.setBlue(Mth.lerp(k, e.getBlue(), B));
    }

    /** 0..MAX: time fade times distance fade. */
    private static float strength(Glow g, float now, Vec3 eye) {
        float age = now - g.start;
        float time = age <= PEAK ? 1 : 1 - (age - PEAK) / (LIFETIME - PEAK);
        double dx = eye.x - (g.glow.x() + 0.5), dz = eye.z - (g.glow.z() + 0.5);
        float near = 1 - (float) (Math.sqrt(dx * dx + dz * dz) / NukeDevice.FLASH_REACH);
        return MAX * Mth.clamp(time, 0, 1) * Mth.clamp(0.35f + 0.65f * near, 0, 1) * (near > 0 ? 1 : 0);
    }
}
