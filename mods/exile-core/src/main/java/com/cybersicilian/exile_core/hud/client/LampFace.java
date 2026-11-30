package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.body.client.BodyClient;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A lit amber screen (design bible, the look of a surface: "lit amber screens with scan lines"). One phosphor colour:
 * the limbs are an amber wireframe that dims as parts are hurt and blinks red when broken; the vitals are rows of lit
 * segments with a soft glow; secondary readings are rows of small segments. Scan lines cross the whole screen.
 */
final class LampFace extends HudFace {
    static final int GROUND = 0xFF120A05, HI = 0xFFFFB347, MID = 0xFFB8741F, DIM = 0xFF3A220C, OFF = 0xFF201206;
    static final int ALERT = 0xFFFF5030, SCAN = 0x46000000;

    @Override
    int ground() { return GROUND; }

    @Override
    void plate(GuiGraphics g, int x, int y, int w, int h, long now) {
        g.fill(x, y, x + w, y + h, GROUND);
    }

    static boolean blink(long now) {
        return (now / 400) % 2 == 0;
    }

    @Override
    void figure(GuiGraphics g, int x, int y, BodyClient.Readout b, long now) {
        for (int i = 0; i < b.health().length; i++) {
            int[] box = BodyClient.box(i);
            int px = x + box[0], py = y + box[1], w = box[2], h = box[3];
            float f = b.health()[i];
            int c = b.broken(i) ? (blink(now) ? ALERT : OFF) : f > 0.66f ? HI : f > 0.25f ? MID : DIM;
            g.fill(px, py, px + w, py + h, Bezel.mix(OFF, c, 0.35f));
            outline(g, px, py, w, h, c);
            if (b.armoured(i)) {   // corner brackets
                px(g, px - 1, py - 1, HI);
                px(g, px + w, py - 1, HI);
                px(g, px - 1, py + h, HI);
                px(g, px + w, py + h, HI);
            }
            if (b.bandaged(i)) g.fill(px, py + h / 2, px + w, py + h / 2 + 1, HI);
            if (b.splinted(i)) g.fill(px + w / 2, py, px + w / 2 + 1, py + h, HI);
        }
    }

    int lit(HudGauge.Reading r, long now) {
        return r.low() && !blink(now) ? MID : HI;
    }

    @Override
    void vital(GuiGraphics g, int x, int y, int w, HudGauge.Reading r, float shown, long now) {
        int c = lit(r, now);
        glyph(g, x, y + GLYPH_Y, r.glyph(), c);
        int segments = Math.max(1, (w + 1) / 3), n = Math.round(shown * segments);
        boolean ready = r.signal() == HudGauge.Signal.READY;
        for (int k = 0; k < segments; k++) {
            int sx = x + BAR_X + k * 3;
            if (k < n) g.fill(sx - 1, y - 1, sx + 3, y + VITAL_H + 1, Bezel.fade(HI, 30));   // the glow
            g.fill(sx, y, sx + 2, y + VITAL_H, k < n ? (ready && k == n - 1 && blink(now) ? 0xFFFFE8C0 : c) : OFF);
        }
    }

    @Override
    void secondary(GuiGraphics g, int x, int y, int w, HudGauge.Reading r, float shown, long now) {
        int c = lit(r, now);
        glyph(g, x, y, r.glyph(), c);
        int small = Math.max(1, w / 2), n = Math.round(shown * small);
        boolean ready = r.signal() == HudGauge.Signal.READY;
        int sweep = (int) ((now / 60) % (small + 6));
        for (int k = 0; k < small; k++) {
            int seg = k < n ? (ready && k == sweep ? 0xFFFFE8C0 : c) : OFF;
            g.fill(x + 7 + k * 2, y + 1, x + 8 + k * 2, y + 4, seg);
        }
    }

    @Override
    void tape(GuiGraphics g, int x, int y, int w, float shown, boolean levelled, int alpha, long now) {
        g.fill(x, y + 5, x + w, y + 6, Bezel.fade(DIM, alpha));
        g.fill(x, y + 5, x + Math.round(w * shown), y + 6, Bezel.fade(MID, alpha));
        int p = x + Math.round((w - 1) * shown);
        g.fill(p - 1, y + 2, p + 2, y + 7, Bezel.fade(levelled ? 0xFFFFE8C0 : HI, alpha));
    }

    @Override
    void overlay(GuiGraphics g, int x, int y, int w, int h, long now) {
        for (int j = 0; j < h; j += 2) g.fill(x, y + j, x + w, y + j + 1, SCAN);
    }
}
