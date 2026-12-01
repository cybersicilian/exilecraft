package io.github.stainlessstasis.satiscraftory.client.panel;

import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Pieces shared by Satiscraftory's skeuomorphic panels (#1271; docs/feedback.md): needles and knob pointers drawn
 * as pixel lines, the knurled knob from {@code miner_parts.png}, and the panel's sounds. Art comes from
 * tools/gui/satiscraftory_panels.py.
 */
public final class PanelDraw {
    public static final ResourceLocation PARTS = Satiscraftory.id("textures/gui/miner_parts.png");
    public static final int PARTS_W = 128, PARTS_H = 64;
    public static final int KNOB_U = 72, KNOB_SIZE = 20;
    /** Needle sweep: -80 degrees (empty) to +80 (full), 0 straight up. */
    public static final float NEEDLE_SWEEP = 160f;
    public static final int NEEDLE = 0xFF7A1E14, KNOB_MARK = 0xFF1E120A, KNOB_TIP = 0xFFE8CC80;

    private PanelDraw() {}

    /** A one-pixel line (needles, pointers), in GUI pixels. */
    public static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int colour) {
        int steps = Math.max(1, Math.round(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
        for (int i = 0; i <= steps; i++) {
            int x = Math.round(Mth.lerp((float) i / steps, x0, x1));
            int y = Math.round(Mth.lerp((float) i / steps, y0, y1));
            g.fill(x, y, x + 1, y + 1, colour);
        }
    }

    /** A dial needle from its pivot, {@code share} (0..1) of the way round the sweep. */
    public static void needle(GuiGraphics g, float pivotX, float pivotY, float length, float share) {
        double a = Math.toRadians(-NEEDLE_SWEEP / 2 + NEEDLE_SWEEP * Mth.clamp(share, 0f, 1f));
        line(g, pivotX, pivotY, pivotX + (float) (length * Math.sin(a)), pivotY - (float) (length * Math.cos(a)), NEEDLE);
    }

    /** The knurled knob centred on (cx, cy), its pointer turned to {@code radians} (0 up, clockwise). */
    public static void knob(GuiGraphics g, int cx, int cy, float radians) {
        g.blit(PARTS, cx - KNOB_SIZE / 2, cy - KNOB_SIZE / 2, KNOB_U, 0, KNOB_SIZE, KNOB_SIZE, PARTS_W, PARTS_H);
        float sx = (float) Math.sin(radians), sy = (float) -Math.cos(radians);
        line(g, cx - 0.5f + sx * 2, cy - 0.5f + sy * 2, cx - 0.5f + sx * 7, cy - 0.5f + sy * 7, KNOB_MARK);
        int tx = Math.round(cx - 0.5f + sx * 7), ty = Math.round(cy - 0.5f + sy * 7);
        g.fill(tx, ty, tx + 1, ty + 1, KNOB_TIP);
    }

    /** Eases a shown angle toward its target the short way round, so a knob turns rather than jumps. */
    public static float turn(float shown, float target, float rate) {
        return shown + Mth.wrapDegrees((float) Math.toDegrees(target - shown)) * (float) Math.PI / 180f * rate;
    }

    /** The detent: a selector knob clicking over. */
    public static void clack() {
        play(SimpleSoundInstance.forUI(SoundEvents.LEVER_CLICK, 1.6f, 0.45f));
        play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.7f, 0.25f));
    }

    /** It won't: the dull knock of a window that can't be chosen. */
    public static void knock() {
        play(SimpleSoundInstance.forUI(SoundEvents.DECORATED_POT_INSERT_FAIL, 1f, 0.6f));
    }

    private static void play(SimpleSoundInstance sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
    }
}
