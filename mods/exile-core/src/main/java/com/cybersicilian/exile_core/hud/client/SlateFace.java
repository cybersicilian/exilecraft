package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.body.client.BodyClient;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Chalk on slate (design bible, the look of a surface: "chalk on slate, carved tallies, brass pointers"). Everything is
 * chalk, rubbed red ochre where it's bad: the limbs are chalk outlines filled with ochre as they're hurt and crossed
 * out when broken; the vitals are bars hatched in coloured chalk inside a faint chalk box; secondary readings are
 * chalk lines. Armour is a brass rim, a splint a strip of wood.
 */
final class SlateFace extends HudFace {
    static final int GROUND = 0xFF2C3134, SPECK = 0xFF353B3E, CHALK = 0xFFE8E4D8, FAINT = 0x46E8E4D8;
    static final int OCHRE = 0xFFD06A40, WOOD = 0xFF8B5A2B;

    @Override
    int ground() { return GROUND; }

    @Override
    void plate(GuiGraphics g, int x, int y, int w, int h, long now) {
        g.fill(x, y, x + w, y + h, GROUND);
        for (int j = 0; j < h; j++) {   // the slate's grain, fixed to the screen so it doesn't crawl
            for (int i = 0; i < w; i++) if (((x + i) * 7 + (y + j) * 13) % 17 == 0) px(g, x + i, y + j, SPECK);
        }
    }

    @Override
    void figure(GuiGraphics g, int x, int y, BodyClient.Readout b, long now) {
        for (int i = 0; i < b.health().length; i++) {
            int[] box = BodyClient.box(i);
            int px = x + box[0], py = y + box[1], w = box[2], h = box[3];
            float hurt = 1 - b.health()[i];
            if (b.armoured(i)) g.fill(px - 1, py - 1, px + w + 1, py + h + 1, Bezel.BRASS);
            if (hurt > 0.02f) g.fill(px, py, px + w, py + h, Bezel.fade(OCHRE, Math.round(40 + 170 * hurt)));
            outline(g, px, py, w, h, CHALK);
            if (b.broken(i)) {
                line(g, px, py, px + w - 1, py + h - 1, OCHRE);
                line(g, px + w - 1, py, px, py + h - 1, OCHRE);
            }
            if (b.bandaged(i)) g.fill(px, py + h / 2 - 1, px + w, py + h / 2 + 1, CHALK);
            if (b.splinted(i)) g.fill(px + w / 2, py - 1, px + w / 2 + 1, py + h + 1, WOOD);
        }
    }

    int ink(HudGauge.Reading r, long now) {
        return r.low() ? Bezel.fade(OCHRE, Math.round(150 + 105 * pulse(now, 900))) : CHALK;
    }

    @Override
    void vital(GuiGraphics g, int x, int y, int w, HudGauge.Reading r, float shown, long now) {
        int ink = ink(r, now), tint = r.low() ? ink : tinted(r, CHALK, 0.2f);   // coloured chalk, rubbed in
        glyph(g, x, y + GLYPH_Y, r.glyph(), tint);
        int bx = x + BAR_X, n = Math.round((w - 2) * shown);
        outline(g, bx, y, w, VITAL_H, FAINT);
        if (n > 0) {
            g.fill(bx + 1, y + 1, bx + 1 + n, y + VITAL_H - 1, Bezel.mix(GROUND, tint, 0.85f));
            int stroke = Bezel.mix(tint, CHALK, 0.45f);
            for (int i = 0; i < n; i++) {   // strokes that lean, as chalk does
                for (int j = 1; j < VITAL_H - 1; j++) if ((i + j) % 4 == 0) px(g, bx + 1 + i, y + j, stroke);
            }
            g.fill(bx + n, y + 1, bx + n + 1, y + VITAL_H - 1, CHALK);   // the hard edge where it stops
        }
        if (r.signal() == HudGauge.Signal.READY) px(g, bx + w - 2, y + 1, Bezel.fade(0xFFFFFFFF, Math.round(255 * pulse(now, 700))));
    }

    @Override
    void secondary(GuiGraphics g, int x, int y, int w, HudGauge.Reading r, float shown, long now) {
        int ink = r.low() ? ink(r, now) : tinted(r, CHALK, 0.35f);
        glyph(g, x, y, r.glyph(), ink);
        int n = Math.round(w * shown);
        for (int i = 0; i < w; i++) {
            int sx = x + BAR_X + i;
            if (i < n) {
                if ((i * 5) % 7 != 0) g.fill(sx, y + 1, sx + 1, y + 4, ink);   // chalk skips on the grain
            } else if (i % 2 == 0) {
                px(g, sx, y + 2, FAINT);
            }
        }
        if (r.signal() == HudGauge.Signal.READY) {   // a chalk star at the end: ready
            int sx = x + BAR_X + Math.min(n + 2, w - 2);
            int a = Math.round(140 + 115 * pulse(now, 700));
            g.fill(sx - 1, y + 2, sx + 2, y + 3, Bezel.fade(CHALK, a));
            g.fill(sx, y + 1, sx + 1, y + 4, Bezel.fade(CHALK, a));
        }
    }

    @Override
    void tape(GuiGraphics g, int x, int y, int w, float shown, boolean levelled, int alpha, long now) {
        scale(g, x, y, w, shown, Bezel.fade(CHALK, alpha), Bezel.fade(levelled ? Bezel.BRASS_HI : Bezel.BRASS, alpha));
    }
}
