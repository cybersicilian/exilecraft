package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.body.client.BodyClient;
import net.minecraft.client.gui.GuiGraphics;

/**
 * What fills the HUD plate's brass bezel: one material and one ink for every reading on it (design bible: "what fills
 * the bezel changes"; the look follows the instrument). The bezel, the layout and which reading sits where never
 * change between faces, so they stay one instrument; only the material does.
 *
 * <ul>
 *   <li>{@link #SLATE}: chalk on slate. The limbs are chalk outlines rubbed ochre where hurt, the vitals are bars
 *       hatched in coloured chalk, and a brass pointer rides a chalk scale. The default: you start with nothing
 *       better.</li>
 *   <li>{@link #GAUGE}: dial glass. An enamel limb plaque and sight glasses showing each reading's liquid. Shown
 *       while you carry or wear an item tagged {@code exile_core:hud_face/gauge}.</li>
 *   <li>{@link #LAMP}: a lit amber screen with scan lines and segment bars. For items tagged
 *       {@code exile_core:hud_face/lamp}.</li>
 * </ul>
 *
 * Hierarchy is the same on every face: the limbs and the four vital bars beside them (health, stamina, mana,
 * calories) are the big pieces, secondary readings are thin rows above the vitals, and the skill you're training is a
 * small scale under a brass rule.
 */
public abstract class HudFace {
    public static final HudFace SLATE = new SlateFace(), GAUGE = new GaugeFace(), LAMP = new LampFace();

    /** Sizes every face draws to (GUI pixels). */
    public static final int COLUMN_W = 39, VITAL_H = 6, VITAL_GAP = 2, SECONDARY_H = 6, TAPE_H = 8;
    /** Where a bar starts after its glyph, and how wide it is. */
    public static final int BAR_X = 7, BAR_W = COLUMN_W - BAR_X;

    /** The plate's ground colour, used to dim things laid on it. */
    abstract int ground();

    /** Fills the inside of the bezel. */
    abstract void plate(GuiGraphics g, int x, int y, int w, int h, long now);

    /** The 16 x 27 limb figure with its top left at x, y. */
    abstract void figure(GuiGraphics g, int x, int y, BodyClient.Readout body, long now);

    /**
     * One vital bar, {@link #COLUMN_W} x {@link #VITAL_H}: the glyph, then a bar from x + {@link #BAR_X};
     * {@code shown} is the eased value.
     */
    abstract void vital(GuiGraphics g, int x, int y, HudGauge.Reading r, float shown, long now);

    /** One secondary row, {@link #COLUMN_W} x 5: the glyph, then a thinner bar from x + {@link #BAR_X}. */
    abstract void secondary(GuiGraphics g, int x, int y, HudGauge.Reading r, float shown, long now);

    /** The skill scale, {@code w} x {@link #TAPE_H}, at {@code alpha}. */
    abstract void tape(GuiGraphics g, int x, int y, int w, float shown, boolean levelled, int alpha, long now);

    /** Drawn over everything inside the bezel (glass glare, scan lines). */
    void overlay(GuiGraphics g, int x, int y, int w, int h, long now) {}

    // ---- Drawing helpers shared by the faces --------------------------------------------------------------------

    static void px(GuiGraphics g, int x, int y, int c) {
        g.fill(x, y, x + 1, y + 1, c);
    }

    static void glyph(GuiGraphics g, int x, int y, HudGlyph glyph, int c) {
        for (int j = 0; j < HudGlyph.SIZE; j++) {
            for (int i = 0; i < HudGlyph.SIZE; i++) if (glyph.at(i, j)) px(g, x + i, y + j, c);
        }
    }

    /** A one-pixel line, stepped like a pencil stroke. */
    static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        int n = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= n; i++) px(g, Math.round(x0 + (x1 - x0) * i / (float) n), Math.round(y0 + (y1 - y0) * i / (float) n), c);
    }

    /** A one-pixel rectangle outline inside x, y, w, h. */
    static void outline(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    /** The brass pointer that rides a scale, its tip at x, y + 3. */
    static void pointer(GuiGraphics g, int x, int y, int c) {
        g.fill(x - 2, y, x + 3, y + 1, c);
        g.fill(x - 1, y + 1, x + 2, y + 2, c);
        g.fill(x, y + 2, x + 1, y + 4, c);
        px(g, x - 2, y, Bezel.BRASS_DARK);
    }

    /** A ruled scale along y + 5 with ticks every tenth (taller every fifth) and the pointer at {@code shown}. */
    static void scale(GuiGraphics g, int x, int y, int w, float shown, int ink, int pointer) {
        g.fill(x, y + 5, x + w, y + 6, ink);
        for (int t = 0; t <= 10; t++) {
            int tx = x + Math.round((w - 1) * t / 10f);
            g.fill(tx, t % 5 == 0 ? y + 3 : y + 4, tx + 1, y + 5, ink);
        }
        pointer(g, x + Math.round((w - 1) * shown), y, pointer);
    }

    /** 0..1, a slow breath for things asking for attention. */
    static float pulse(long now, float periodMs) {
        return 0.5f + 0.5f * (float) Math.sin(now / periodMs * Math.PI * 2);
    }
}
