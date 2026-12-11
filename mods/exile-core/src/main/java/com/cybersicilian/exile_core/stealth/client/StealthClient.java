package com.cybersicilian.exile_core.stealth.client;

import com.cybersicilian.exile.rules.stealth.StealthEye;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.stealth.StealthSync;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * The Rogue's Stealth as the player feels it (#1429): the shadows close in round the edge of the view as Stealth fills
 * and fall back as it drains, beneath the HUD. No gauge, no number. Nothing shows without the perk (the meter stays 0).
 *
 * <p>The stealth eye ({@link StealthEye}): while the player crouches, a small inked eye sits over the crosshair. Shut
 * with lashes down when nobody notices them, its lids part as someone half sees them or a hostile turns to look, and it
 * opens wide, iris gone red, when they are seen or hunted. It opens quickly and closes slowly, as a watcher's
 * suspicion does. The pocket view draws the same eye over the coat flap ({@link #drawEye}).
 */
public final class StealthClient {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stealth"),
            EYE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stealth_eye");
    /** The eye's ink, lids' white, iris (calm, then seen) and pupil, as ARGB without alpha. */
    private static final int INK = 0x2A1F14, BONE = 0xE8DCC0, IRIS = 0x8A5A2B, IRIS_SEEN = 0xA3271F, PUPIL = 0x120C08;
    /** Half the eye's width and its widest half-height, in GUI pixels; how far over the crosshair it sits. */
    private static final int HALF_W = 7, HALF_H = 4, OVER_CROSSHAIR = 13;
    /** Darkest the edge gets at full Stealth (alpha, 0..255), and how much of the shorter side the shadow reaches. */
    private static final int MAX_ALPHA = 150;
    private static final float REACH = 0.22f, STRIPS = 24;

    private static float shown, eyeOpen, eyeAlpha, eyeRed;

    private StealthClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> {
            e.registerBelowAll(LAYER, StealthClient::render);
            e.registerAbove(VanillaGuiLayers.CROSSHAIR, EYE, StealthClient::renderEye);
        });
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

    /** Eases the eye toward what the server last said: open quickly, shut slowly; fades in only while crouched. */
    static void ease(float ticks) {
        Minecraft mc = Minecraft.getInstance();
        boolean crouched = mc.player != null && (mc.player.isCrouching() || mc.player.isShiftKeyDown());
        float level = StealthSync.clientEye();
        float open = (float) StealthEye.openness(level);
        float k = Math.min(1, ticks * (open > eyeOpen ? 0.45f : 0.08f));
        eyeOpen += (open - eyeOpen) * k;
        float red = StealthEye.state(level) == StealthEye.State.DETECTED ? 1 : 0;
        eyeRed += (red - eyeRed) * Math.min(1, ticks * 0.3f);
        eyeAlpha += ((crouched ? 1 : 0) - eyeAlpha) * Math.min(1, ticks * 0.2f);
    }

    static void renderEye(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        ease(delta.getRealtimeDeltaTicks());
        if (eyeAlpha < 0.03f) return;
        drawEye(g, g.guiWidth() / 2, g.guiHeight() / 2 - OVER_CROSSHAIR);
    }

    /**
     * Draws the stealth eye as it stands now, centred on {@code cx, cy}: pixel by pixel, an almond whose lids part
     * with {@link #eyeOpen}. Shut, it is a lowered lid with three lashes.
     */
    public static void drawEye(GuiGraphics g, int cx, int cy) {
        int a = Mth.clamp(Math.round(eyeAlpha * 235), 0, 255) << 24;
        if (a == 0) return;
        int ink = a | INK, bone = a | BONE, pupil = a | PUPIL;
        int iris = a | lerpRgb(IRIS, IRIS_SEEN, eyeRed);
        for (int x = -HALF_W; x <= HALF_W; x++) {
            double t = x / (HALF_W + 0.5);
            int half = (int) Math.round(HALF_H * Math.sqrt(Math.max(0, 1 - t * t)));
            int gap = Math.round(half * eyeOpen);
            int px = cx + x;
            if (gap <= 0) {   // shut: the lid's curve, sagging in the middle, lashes hanging from it
                int y = cy + (int) Math.round(1.5 * (1 - t * t));
                g.fill(px, y, px + 1, y + 1, ink);
                if (x == -4 || x == 0 || x == 4) g.fill(px, y + 1, px + 1, y + 3, ink);
                continue;
            }
            for (int y = -gap + 1; y <= gap - 1; y++) {
                double r2 = x * x + y * y;
                int c = r2 <= 1.5 ? pupil : r2 <= 9.5 ? iris : bone;
                g.fill(px, cy + y, px + 1, cy + y + 1, c);
            }
            g.fill(px, cy - gap, px + 1, cy - gap + 1, ink);   // upper lid
            g.fill(px, cy + gap, px + 1, cy + gap + 1, ink);   // lower lid
            if (Math.abs(x) == HALF_W) g.fill(px, cy - gap, px + 1, cy + gap + 1, ink);   // the corners
        }
        if (eyeOpen > 0.5f) {   // wide: a lash or two on the upper lid, raised
            for (int x : new int[] {-4, 0, 4}) {
                int half = (int) Math.round(HALF_H * Math.sqrt(Math.max(0, 1 - Math.pow(x / (HALF_W + 0.5), 2))));
                int top = cy - Math.round(half * eyeOpen);
                g.fill(cx + x, top - 2, cx + x + 1, top, ink);
            }
        }
    }

    private static int lerpRgb(int from, int to, float k) {
        int r = Math.round(Mth.lerp(k, (from >> 16) & 0xFF, (to >> 16) & 0xFF));
        int gr = Math.round(Mth.lerp(k, (from >> 8) & 0xFF, (to >> 8) & 0xFF));
        int b = Math.round(Mth.lerp(k, from & 0xFF, to & 0xFF));
        return (r << 16) | (gr << 8) | b;
    }
}
