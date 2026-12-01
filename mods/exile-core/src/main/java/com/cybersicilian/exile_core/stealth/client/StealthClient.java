package com.cybersicilian.exile_core.stealth.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.stealth.StealthSync;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * The Rogue's Stealth as the player feels it (#1429): the shadows close in round the edge of the view as Stealth fills
 * and fall back as it drains, beneath the HUD. No gauge, no number. Nothing shows without the perk (the meter stays 0).
 */
public final class StealthClient {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stealth");
    /** Darkest the edge gets at full Stealth (alpha, 0..255), and how much of the shorter side the shadow reaches. */
    private static final int MAX_ALPHA = 150;
    private static final float REACH = 0.22f, STRIPS = 24;

    private static float shown;

    private StealthClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerBelowAll(LAYER, StealthClient::render));
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        shown = Mth.lerp(0.05f, shown, StealthSync.clientMeter());
        if (shown < 0.02f) return;
        int w = g.guiWidth(), h = g.guiHeight();
        int a = (int) (shown * MAX_ALPHA) << 24;
        int band = Math.max(4, (int) (Math.min(w, h) * REACH * shown));
        g.fillGradient(0, 0, w, band, a, 0);
        g.fillGradient(0, h - band, w, h, 0, a);
        for (int i = 0; i < STRIPS; i++) {   // the sides: vertical strips fading inward
            int x0 = (int) (band * i / STRIPS), x1 = (int) (band * (i + 1) / STRIPS);
            int c = (int) ((1 - i / STRIPS) * shown * MAX_ALPHA) << 24;
            g.fill(x0, 0, x1, h, c);
            g.fill(w - x1, 0, w - x0, h, c);
        }
    }
}
