package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile.rules.bestiary.StudyTrack;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import com.cybersicilian.exile_core.ui.client.SketchFrame;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector2f;

/**
 * Inks a page's figures as pencil sketches, all at once ({@link SketchFrame} reads the whole page's drawing back once, so
 * ten sketches cost what one does), and finds where a figure's points fall.
 */
public final class PlateInk {
    private PlateInk() {}

    /** The page's own units, as the screen has them: the Ledger draws scaled up, but a scissor box is in screen space. */
    public record Page(float k, float tx, float ty) {
        public float x(float x) { return tx + x * k; }

        public float y(float y) { return ty + y * k; }

        public void scissor(GuiGraphics g, int x, int y, int w, int h) {
            g.enableScissor(Math.round(x(x)), Math.round(y(y)), Math.round(x(x + w)), Math.round(y(y + h)));
        }
    }

    /** Washes come in tenths, so a page with figures studied to many depths still inks in a few passes. */
    private static final int WASH_STEPS = 10;

    /** How much watercolour a page's sketches carry: its study from bare sketch (0) to full page (1), in tenths. */
    public static float wash(StudyTrack track) {
        return Math.round(track.progress() * WASH_STEPS) / (float) WASH_STEPS;
    }

    /** The box round some points. */
    record Box(float x0, float y0, float x1, float y1) {
        static Box of(List<Vector2f> points) {
            float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
            for (Vector2f p : points) {
                x0 = Math.min(x0, p.x);
                y0 = Math.min(y0, p.y);
                x1 = Math.max(x1, p.x);
                y1 = Math.max(y1, p.y);
            }
            return new Box(x0, y0, x1, y1);
        }
    }

    /** Inks what {@code draw} draws in pencil alone ({@link #draw(GuiGraphics, int, int, int, int, float, BiConsumer)}). */
    public static void draw(GuiGraphics g, int x, int y, int w, int h, BiConsumer<GuiGraphics, Page> draw) {
        draw(g, x, y, w, h, 0f, draw);
    }

    /**
     * Inks what {@code draw} draws, inside the page box {@code x, y, w, h}, over {@code wash} of watercolour (0 to 1,
     * {@link #wash}); it draws unscaled, at the page's scaled size.
     */
    public static void draw(GuiGraphics g, int x, int y, int w, int h, float wash, BiConsumer<GuiGraphics, Page> draw) {
        Matrix4f m = g.pose().last().pose();
        Page at = new Page(m.m00(), m.m30(), m.m31());
        g.pose().pushPose();
        g.pose().setIdentity();
        SketchFrame.draw(g, Math.round(at.x(x)), Math.round(at.y(y)), Math.round(w * at.k), Math.round(h * at.k), LedgerScreen.INK, at.k, wash,
                page -> draw.accept(page, at));
        g.pose().popPose();
    }

    /** A pen that only notes where each point falls, inside the box {@code x0, y0} to {@code x1, y1}. */
    static class Points implements VertexConsumer {
        final List<Vector2f> at = new ArrayList<>();
        private final float x0, y0, x1, y1;

        Points(float x0, float y0, float x1, float y1) {
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (x >= x0 && x < x1 && y >= y0 && y < y1) at.add(new Vector2f(x, y));
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }

        @Override
        public VertexConsumer setUv(float u, float v) { return this; }

        @Override
        public VertexConsumer setUv1(int u, int v) { return this; }

        @Override
        public VertexConsumer setUv2(int u, int v) { return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
