package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_core.survey.SurveySync;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The sextant's graticule on the open atlas (#1790): parallels and meridians in faded ink over the sheets, lettered
 * where they meet the plate's left and top edges. It shows once the server says the map draws the sextant's layer
 * ({@link Layer#STRUCTURES}: the sextant carried, at its Exploration level) and the dimension lies on the globe (a
 * {@link Geo.Frame}). The step widens as you zoom out so the lines stay a readable distance apart.
 *
 * The lines are found per pair of pixels: a pixel is on a line where the latitude (or longitude) band changes from its
 * neighbour's. The found pixels are kept until the view moves, so a still atlas costs nothing.
 */
final class AtlasGraticule {
    private static final int LINE = 0x906A5638;
    private static final int LABEL = 0xFF6A5638;
    /** Steps tried, in degrees, finest first. */
    private static final int[] STEPS = {1, 2, 5, 10, 15, 30, 45, 90};
    /** The fewest pixels between two lines. */
    private static final float GAP = 28;
    private static final int CELL = 2;

    private static String key = "";
    private static int[] dots = new int[0];
    private static int count;

    private AtlasGraticule() {
    }

    /** Draws the graticule on plate {@code p} centred on ({@code cx, cz}) at {@code ppb} pixels a block, if it shows. */
    static void draw(GuiGraphics g, Font font, ResourceLocation dim, int[] p, double cx, double cz, float ppb) {
        if (!SurveySync.client().contains(Layer.STRUCTURES)) return;
        Geo.Frame frame = GeoFrames.client(dim);
        if (frame == null) return;
        float perDegree = (float) (frame.pole() / 180 * ppb);
        int step = STEPS[STEPS.length - 1];
        for (int s : STEPS) {
            if (s * perDegree >= GAP) {
                step = s;
                break;
            }
        }
        String now = dim + "|" + Arrays.toString(p) + "|" + cx + "|" + cz + "|" + ppb + "|" + frame + "|" + step;
        if (!now.equals(key)) {
            find(frame, p, cx, cz, ppb, step);
            key = now;
        }
        for (int i = 0; i < count; i += 2) {
            g.fill(dots[i], dots[i + 1], dots[i] + 1, dots[i + 1] + 1, LINE);
        }
        letter(g, font, frame, p, cx, cz, ppb, step);
    }

    private static Geo.Position at(Geo.Frame frame, int[] p, double cx, double cz, float ppb, int px, int py) {
        double x = cx + (px - (p[0] + p[2]) / 2.0) / ppb;
        double z = cz + (py - (p[1] + p[3]) / 2.0) / ppb;
        return Geo.at(frame, x, 0, z);
    }

    private static void find(Geo.Frame frame, int[] p, double cx, double cz, float ppb, int step) {
        int cols = (p[2] - p[0]) / CELL + 2, rows = (p[3] - p[1]) / CELL + 2;
        int[] lat = new int[cols * rows], lon = new int[cols * rows];
        boolean[] nearPole = new boolean[cols * rows];
        double poleBand = 90 - step * 1.5; // meridians crowd toward the poles: stop them a step and a half short
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Geo.Position pos = at(frame, p, cx, cz, ppb, p[0] + c * CELL, p[1] + r * CELL);
                int i = r * cols + c;
                lat[i] = (int) Math.floor(pos.latitude() / step);
                lon[i] = (int) Math.floor(pos.longitude() / step);
                nearPole[i] = Math.abs(pos.latitude()) > poleBand;
            }
        }
        count = 0;
        for (int r = 0; r < rows - 1; r++) {
            for (int c = 0; c < cols - 1; c++) {
                int i = r * cols + c;
                boolean parallel = lat[i] != lat[i + 1] || lat[i] != lat[i + cols];
                boolean meridian = !nearPole[i] && (lon[i] != lon[i + 1] || lon[i] != lon[i + cols]);
                int x = p[0] + c * CELL, y = p[1] + r * CELL;
                if ((parallel || meridian) && ((x + y) / CELL) % 2 == 0) add(x, y); // dotted, so the sheets read through
            }
        }
    }

    private static void add(int x, int y) {
        if (count + 2 > dots.length) dots = Arrays.copyOf(dots, Math.max(64, dots.length * 2));
        dots[count++] = x;
        dots[count++] = y;
    }

    /** Parallels lettered down the left edge, meridians along the top, where each crosses. */
    private static void letter(GuiGraphics g, Font font, Geo.Frame frame, int[] p, double cx, double cz, float ppb, int step) {
        int lastY = Integer.MIN_VALUE;
        int prev = (int) Math.floor(at(frame, p, cx, cz, ppb, p[0] + 1, p[1]).latitude() / step);
        for (int y = p[1] + 1; y < p[3]; y++) {
            int band = (int) Math.floor(at(frame, p, cx, cz, ppb, p[0] + 1, y).latitude() / step);
            if (band != prev && y - lastY > 10) {
                small(g, font, Geo.latitude(Math.max(band, prev) * step, 0), p[0] + 2, y + 1);
                lastY = y;
            }
            prev = band;
        }
        int lastX = Integer.MIN_VALUE;
        Geo.Position first = at(frame, p, cx, cz, ppb, p[0], p[1] + 1);
        prev = (int) Math.floor(first.longitude() / step);
        for (int x = p[0] + 1; x < p[2]; x++) {
            Geo.Position pos = at(frame, p, cx, cz, ppb, x, p[1] + 1);
            int band = (int) Math.floor(pos.longitude() / step);
            if (band != prev && x - lastX > 30 && Math.abs(pos.latitude()) < 90 - step * 1.5) {
                int deg = Math.abs(band - prev) > 1 ? 180 : Math.max(band, prev) * step; // a jump of bands is the antimeridian
                small(g, font, Geo.longitude(deg, 0), x + 2, p[1] + 2);
                lastX = x;
            }
            prev = band;
        }
    }

    private static void small(GuiGraphics g, Font font, String s, int x, int y) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 30);
        pose.scale(0.5f, 0.5f, 1);
        g.drawString(font, s, 0, 0, LABEL, false);
        pose.popPose();
    }
}
