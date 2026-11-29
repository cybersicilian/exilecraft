package com.cybersicilian.exile_core.body.client;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.BodyClientState;
import com.cybersicilian.exile_core.body.BodySync;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The body on the HUD (Design tab: The UI kit, HUD; The body): one small figure in the top-left corner, each part
 * tinted from green to red by its health, broken parts dark with a red edge, bandages as a white band and splints as
 * a brown bar; active sicknesses are listed beside it. Shown only while a part is hurt, treated or sick. A hurt head darkens the edges of the view. No screen.
 */
public final class BodyClient {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "body");
    private static final int X = 4;
    private static final int Y = 4;
    private static final int OUTLINE = 0xFF1A1208;

    private BodyClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, BodyClient::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && BodyClientState.get().noSprint() && mc.player.isSprinting()) {
                mc.player.setSprinting(false);
            }
        });
    }

    /** Food poisoning green, lung sickness grey, infection red, Resonance sickness blue. */
    static final int[] SICK_COLOURS = {0x7AA040, 0x9A9A90, 0xB04030, 0x4A80D0};

    /** x, y, width, height of each part in the figure, in {@link BodyPart} order (seen from behind). */
    private static final int[][] BOXES = {
            {5, 0, 6, 6},    // head
            {5, 7, 6, 9},    // torso
            {1, 7, 3, 9},    // left arm
            {12, 7, 3, 9},   // right arm
            {5, 17, 3, 10},  // left leg
            {8, 17, 3, 10},  // right leg
    };

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        BodySync s = BodyClientState.get();
        if (s.blur() > 0.01f) vignette(g, s.blur());
        int textX = X;
        if (s.present() && needsShowing(s)) {
            for (BodyPart p : BodyPart.values()) part(g, p, s);
            textX = X + 19;
        }
        // Each sickness is a small coloured drop beside the figure, pulsing slowly (no names on the HUD; the Ledger's
        // Body page names them and their cures).
        int y = Y + 1;
        float pulse = 0.7f + 0.3f * (float) Math.sin(System.currentTimeMillis() / 500.0);
        for (Sickness k : Sickness.values()) {
            if ((s.sick() & (1 << k.ordinal())) == 0) continue;
            int c = SICK_COLOURS[k.ordinal() % SICK_COLOURS.length];
            int a = (int) (pulse * 255) << 24;
            g.fill(textX + 1, y, textX + 4, y + 1, a | c);
            g.fill(textX, y + 1, textX + 5, y + 5, a | c);
            g.fill(textX + 1, y + 5, textX + 4, y + 6, a | c);
            g.fill(textX + 1, y + 2, textX + 2, y + 3, a | 0xFFFFFF);   // the glint
            y += 8;
        }
    }

    /**
     * Contextual (Design tab: HUD, kept minimal): the figure shows only while something is wrong or being treated,
     * so a healthy body leaves the corner empty. The Ledger's Body page always shows it.
     */
    static boolean needsShowing(BodySync s) {
        if (s.bandaged() != 0 || s.splinted() != 0 || s.sick() != 0) return true;
        for (float f : s.fractions()) if (f < 0.98f) return true;
        return false;
    }

    private static void part(GuiGraphics g, BodyPart p, BodySync s) {
        int[] b = BOXES[p.ordinal()];
        int x = X + b[0], y = Y + b[1], w = b[2], h = b[3];
        float f = s.fractions()[p.ordinal()];
        boolean broken = f <= 0.001f;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, broken ? 0xFFB01010 : OUTLINE);
        g.fill(x, y, x + w, y + h, broken ? 0xFF401010 : tint(f));
        if ((s.bandaged() & (1 << p.ordinal())) != 0) g.fill(x, y + h / 2 - 1, x + w, y + h / 2 + 1, 0xFFF0F0E8);
        if ((s.splinted() & (1 << p.ordinal())) != 0) g.fill(x + w / 2, y, x + w / 2 + 1, y + h, 0xFF8B5A2B);
    }

    /** Green at full health through yellow to red at zero. */
    public static int tint(float f) {
        f = Math.max(0, Math.min(1, f));
        int r = f > 0.5f ? (int) (255 * (1 - f) * 2) : 255;
        int gr = f > 0.5f ? 255 : (int) (255 * f * 2);
        return 0xFF000000 | (Math.min(255, r) << 16) | (Math.min(255, gr) << 8) | 0x30;
    }

    private static void vignette(GuiGraphics g, float blur) {
        int w = g.guiWidth(), h = g.guiHeight();
        int a = (int) (Math.min(1f, blur) * 200) << 24;
        int band = Math.max(8, (int) (Math.min(w, h) * 0.25f * blur));
        g.fillGradient(0, 0, w, band, a, 0);
        g.fillGradient(0, h - band, w, h, 0, a);
    }
}
