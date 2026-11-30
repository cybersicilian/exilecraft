package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.body.client.BodyClient;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Dial glass (design bible, the look of a surface: "dials, gauges, sight glasses"). A cream dial face under glass:
 * the limbs are an enamel plaque tinted by health, and every reading is a sight glass showing its liquid (the
 * vitals with quarter marks, the secondary readings thinner). Armour is a steel rim on the plaque.
 */
final class GaugeFace extends HudFace {
    static final int GROUND = 0xFFE2D9BF, EDGE = 0xFFCFC3A2, INK = 0xFF2A2018, RED = 0xFFB0281E, GLASS = 0xFFF1ECDD;
    static final int STEEL = 0xFF9AA2AA, BROKEN = 0xFF401010, BANDAGE = 0xFFF0F0E8, WOOD = 0xFF8B5A2B;
    @Override
    int ground() { return GROUND; }

    @Override
    void plate(GuiGraphics g, int x, int y, int w, int h, long now) {
        g.fill(x, y, x + w, y + h, EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, GROUND);
    }

    @Override
    void figure(GuiGraphics g, int x, int y, BodyClient.Readout b, long now) {
        for (int i = 0; i < b.health().length; i++) {
            int[] box = BodyClient.box(i);
            int px = x + box[0], py = y + box[1], w = box[2], h = box[3];
            g.fill(px - 1, py - 1, px + w + 1, py + h + 1, b.armoured(i) ? STEEL : INK);
            g.fill(px, py, px + w, py + h, b.broken(i) ? BROKEN : BodyClient.tint(b.health()[i]));
            if (b.bandaged(i)) g.fill(px, py + h / 2 - 1, px + w, py + h / 2 + 1, BANDAGE);
            if (b.splinted(i)) g.fill(px + w / 2, py, px + w / 2 + 1, py + h, WOOD);
        }
    }

    @Override
    void vital(GuiGraphics g, int x, int y, int w, HudGauge.Reading r, float shown, long now) {
        glyph(g, x, y + GLYPH_Y, r.glyph(), r.low() ? RED : INK);
        glass(g, x + BAR_X, y, w, VITAL_H, r, shown, now);
        for (int t = 1; t < 4; t++) px(g, x + BAR_X + 1 + Math.round((w - 3) * t / 4f), y + 1, INK);   // quarter marks
    }

    @Override
    void secondary(GuiGraphics g, int x, int y, int w, HudGauge.Reading r, float shown, long now) {
        glyph(g, x, y, r.glyph(), r.low() ? RED : INK);
        glass(g, x + BAR_X, y, w, 5, r, shown, now);
    }

    /** A sight glass {@code w} x {@code h} with brass end caps, showing the reading's liquid up to {@code shown}. */
    static void glass(GuiGraphics g, int bx, int y, int w, int h, HudGauge.Reading r, float shown, long now) {
        int inner = w - 2;
        g.fill(bx, y, bx + w, y + h, INK);
        g.fill(bx + 1, y + 1, bx + w - 1, y + h - 1, GLASS);
        int n = Math.round(inner * shown);
        if (n > 0) {
            int liquid = r.low() ? Bezel.mix(r.colour(), RED, pulse(now, 900)) : r.colour();
            g.fill(bx + 1, y + 1, bx + 1 + n, y + h - 1, liquid);
            g.fill(bx + 1, y + 1, bx + 1 + n, y + 2, Bezel.mix(liquid, 0xFFFFFF, 0.35f));
        }
        g.fill(bx - 1, y, bx + 1, y + h, Bezel.BRASS);            // the glass's brass end caps
        g.fill(bx + w - 1, y, bx + w + 1, y + h, Bezel.BRASS);
        if (r.signal() == HudGauge.Signal.READY) {                // light runs along the full glass
            int at = (int) ((now / 20) % (inner + 10)) - 5;
            if (at >= 0 && at < inner - 2) g.fill(bx + 1 + at, y + 1, bx + 4 + at, y + 2, 0xC8FFFFFF);
        }
    }

    @Override
    void tape(GuiGraphics g, int x, int y, int w, float shown, boolean levelled, int alpha, long now) {
        scale(g, x, y, w, shown, Bezel.fade(INK, alpha), Bezel.fade(levelled ? Bezel.BRASS_HI : Bezel.BRASS, alpha));
    }

    @Override
    void overlay(GuiGraphics g, int x, int y, int w, int h, long now) {
        for (int i = 0; i < 10; i++) line(g, x + w - 3 - i, y + 1, x + w - 2, y + 2 + i, 0x1CFFFFFF);   // glare on the glass
    }
}
