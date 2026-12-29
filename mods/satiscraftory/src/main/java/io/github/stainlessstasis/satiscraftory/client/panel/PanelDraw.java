package io.github.stainlessstasis.satiscraftory.client.panel;

import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.manifold.client.util.GuiRenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Pieces shared by Satiscraftory's skeuomorphic panels (#1271; docs/feedback.md): swept dials, selector pointers,
 * the knurled knob from {@code miner_parts.png}, and the panel's sounds. Art comes from
 * tools/gui/satiscraftory_panels.py.
 */
public final class PanelDraw {
    public static final ResourceLocation PARTS = Satiscraftory.id("textures/gui/miner_parts.png");
    public static final int PARTS_W = 128, PARTS_H = 64;
    public static final int KNOB_U = 72, KNOB_SIZE = 20;
    /** Needle sweep: -80 degrees (empty) to +80 (full), 0 straight up. */
    public static final float NEEDLE_SWEEP = 160f;
    // Match the pack's dusk dials without requiring Exile Core in the standalone mod.
    private static final int FACE = 0xFF080504, TRACK = 0xFF3B2F22, BRASS = 0xFFC9A45A, FILL = 0xFF8FBF6A;
    public static final int NEEDLE = 0xFFF0D58E, KNOB_MARK = NEEDLE, KNOB_TIP = 0xFFFFF0CA;

    private PanelDraw() {}

    /** A one-pixel line for knob pointers, in GUI pixels. */
    public static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int colour) {
        int steps = Math.max(1, Math.round(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
        for (int i = 0; i <= steps; i++) {
            int x = Math.round(Mth.lerp((float) i / steps, x0, x1));
            int y = Math.round(Mth.lerp((float) i / steps, y0, y1));
            g.fill(x, y, x + 1, y + 1, colour);
        }
    }

    /** A sector, clockwise from twelve. Queue its quads together with the panel's other GUI fills. */
    private static void arc(GuiGraphics g, float x, float y, float inner, float outer, float from, float to, int colour) {
        if (to <= from) return;
        var v = g.bufferSource().getBuffer(RenderType.gui());
        var m = g.pose().last().pose();
        int steps = (int) Math.ceil((to - from) * outer / 3);
        float sx = Mth.sin(from), sy = -Mth.cos(from);
        for (int i = 1; i <= steps; i++) {
            float a = Mth.lerp((float) i / steps, from, to);
            float nx = Mth.sin(a), ny = -Mth.cos(a);
            v.addVertex(m, x + sx * inner, y + sy * inner, 0).setColor(colour);
            v.addVertex(m, x + nx * inner, y + ny * inner, 0).setColor(colour);
            v.addVertex(m, x + nx * outer, y + ny * outer, 0).setColor(colour);
            v.addVertex(m, x + sx * outer, y + sy * outer, 0).setColor(colour);
            sx = nx;
            sy = ny;
        }
    }

    // Small controls use a cut-in glyph when no ore has been selected.
    private static final int[] PICK = {0b0011100, 0b0111110, 0b0001111, 0b0011011, 0b0110001, 0b1100000, 0b1000000};
    private static final int[] SPEED = {0b00100, 0b01010, 0b10101, 0b01010, 0b10001};

    private static void glyph(GuiGraphics g, int x, int y, int[] rows) {
        for (int i = 0; i < rows.length; i++) {
            for (int j = 0; j < rows.length; j++) {
                if ((rows[i] & 1 << (rows.length - 1 - j)) != 0) g.fill(x + j, y + i, x + j + 1, y + i + 1, 0xFFE8DCC0);
            }
        }
    }

    /** The narrow sample windows keep their half-dials and original sweep. */
    public static void needle(GuiGraphics g, float pivotX, float pivotY, float length, float share) {
        float half = Mth.DEG_TO_RAD * NEEDLE_SWEEP / 2;
        float a = Mth.lerp(Mth.clamp(share, 0f, 1f), -half, half);
        float x = pivotX + 0.5f, y = pivotY + 0.5f;
        arc(g, x, y, 0, length + 2, -Mth.HALF_PI, Mth.HALF_PI, FACE);
        arc(g, x, y, length + 0.5f, length + 1.5f, -half, half, BRASS);
        arc(g, x, y, length - 2, length, -half, half, TRACK);
        arc(g, x, y, length - 2, length, -half, a, FILL);
        arc(g, x, y, length - 2, length + 0.5f, a - 0.13f, a + 0.13f, NEEDLE);
        glyph(g, (int) x - 2, (int) y - 5, SPEED);
    }

    /** A selection has a direction, with no accumulated fill. Leave the ore icons on their original radius. */
    public static void selector(GuiGraphics g, int x, int y, int radius) {
        arc(g, x, y, 0, radius + 5, 0, Mth.TWO_PI, FACE);
        arc(g, x, y, radius + 3, radius + 4, 0, Mth.TWO_PI, BRASS);
        arc(g, x, y, radius - 10, radius + 2, 0, Mth.TWO_PI, TRACK);
        g.flush();
    }

    /** The knurled knob centred on (cx, cy), its pointer turned to {@code radians} (0 up, clockwise). */
    public static void knob(GuiGraphics g, int cx, int cy, float radians, ItemStack ore) {
        g.blit(PARTS, cx - KNOB_SIZE / 2, cy - KNOB_SIZE / 2, KNOB_U, 0, KNOB_SIZE, KNOB_SIZE, PARTS_W, PARTS_H);
        arc(g, cx, cy, 0, 8, 0, Mth.TWO_PI, FACE);
        arc(g, cx, cy, 6, 7, 0, Mth.TWO_PI, BRASS);
        int tx = Math.round(cx - 0.5f + Mth.sin(radians) * 7);
        int ty = Math.round(cy - 0.5f - Mth.cos(radians) * 7);
        g.fill(tx - 1, ty, tx + 2, ty + 1, KNOB_MARK);
        g.fill(tx, ty - 1, tx + 1, ty + 2, KNOB_MARK);
        g.fill(tx, ty, tx + 1, ty + 1, KNOB_TIP);
        if (ore.isEmpty()) glyph(g, cx - 3, cy - 3, PICK);
        else GuiRenderUtils.scaledItem(g, ore, cx, cy, 0.5f);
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
