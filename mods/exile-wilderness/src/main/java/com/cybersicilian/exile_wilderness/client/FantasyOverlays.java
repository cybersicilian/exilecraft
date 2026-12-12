package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.geo.FantasyPlate;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.BorderGrid;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.RoadLine;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.SeatKind;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.SeatMark;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.StreamLine;
import com.cybersicilian.exile_wilderness.world.atlas.FantasyOverlaySync;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Draws the bundle-driven fantasy map overlays over {@link AtlasLedgerPage} (#3207), in the palette and hand of
 * {@code tools/fantasy-map/web/js/{paint,lines,marks}.js}:
 * <ol>
 *   <li>dotted rubric region borders ({@link #RUBRIC_BORDER}),</li>
 *   <li>rivers thickening downstream by width class 1..6 ({@link #RIVER}),</li>
 *   <li>Annal roads dashed and trails/sea lanes dotted ({@link #ROAD}), and</li>
 *   <li>Annal seats sized by population plus fallen seats (delves) in rubric red.</li>
 * </ol>
 */
final class FantasyOverlays {
    private static final int RIVER = 0xFF304E64;
    private static final int ROAD = 0xFF70321C;
    private static final int RUBRIC_BORDER = 0xC0802A1E;
    private static final int INK = 0xFF362619;
    private static final int PAPER = 0xFFE8D8B4;
    private static final int RUBRIC = 0xFF802A1E;

    private static final long ASK_EVERY_MS = 1000;
    private static final float ROAD_MIN_PPB = 0.125f;

    private static volatile FantasyOverlaySync.Answer held = FantasyOverlaySync.Answer.EMPTY;
    private static long askedAt;

    static {
        FantasyOverlaySync.onAnswer = a -> held = a == null ? FantasyOverlaySync.Answer.EMPTY : a;
    }

    private FantasyOverlays() {}

    static void clear() {
        held = FantasyOverlaySync.Answer.EMPTY;
        askedAt = 0;
    }

    /**
     * Draws dotted region borders, rivers by width, Annal roads and Annal seats over plate {@code p}, asking the
     * server for fresh data at most once a second when the view moves off what we hold. Returns the seat mark under
     * {@code (mouseX, mouseY)}, or null.
     */
    @Nullable
    static SeatMark draw(GuiGraphics g, int[] p, String dim, double cx, double cz, float ppb, int mouseX, int mouseY) {
        if (!Level.OVERWORLD.location().toString().equals(dim)) return null;
        float midX = (p[0] + p[2]) / 2f, midY = (p[1] + p[3]) / 2f;
        int x0 = (int) Math.floor(cx - (midX - p[0]) / ppb);
        int z0 = (int) Math.floor(cz - (midY - p[1]) / ppb);
        int x1 = (int) Math.ceil(cx + (p[2] - midX) / ppb);
        int z1 = (int) Math.ceil(cz + (p[3] - midY) / ppb);
        askIfNeeded(x0, z0, x1, z1);

        FantasyOverlaySync.Answer a = held;
        drawBorders(g, p, a.borders(), midX, midY, cx, cz, ppb);
        drawStreams(g, p, a, midX, midY, cx, cz, ppb);
        if (ppb >= ROAD_MIN_PPB) {
            drawRoads(g, p, a, midX, midY, cx, cz, ppb);
        }
        return drawSeats(g, p, a, midX, midY, cx, cz, ppb, mouseX, mouseY);
    }

    private static void askIfNeeded(int x0, int z0, int x1, int z1) {
        long now = System.currentTimeMillis();
        if (now - askedAt < ASK_EVERY_MS || Minecraft.getInstance().getConnection() == null) return;
        FantasyOverlaySync.Answer a = held;
        boolean covers = a != FantasyOverlaySync.Answer.EMPTY
                && x0 >= a.x0() && x1 <= a.x1() && z0 >= a.z0() && z1 <= a.z1();
        if (covers && now - askedAt < 5000) return;
        int padX = Math.max(128, (x1 - x0) / 3);
        int padZ = Math.max(128, (z1 - z0) / 3);
        askedAt = now;
        PacketDistributor.sendToServer(new FantasyOverlaySync.Ask(x0 - padX, z0 - padZ, x1 + padX, z1 + padZ));
    }

    /** Dotted rubric borders along adjacent cells of distinct known regions (after paint.js). */
    private static void drawBorders(GuiGraphics g, int[] p, BorderGrid b, float midX, float midY,
                                    double cx, double cz, float ppb) {
        if (b.side() <= 1) return;
        for (int row = 0; row < b.side(); row++) {
            for (int col = 0; col < b.side(); col++) {
                if (b.isBorderEdge(col, row, 1, 0)) {
                    float ex = midX + (float) ((b.x0() + (col + 1) * b.step() - cx) * ppb);
                    float yA = midY + (float) ((b.z0() + row * b.step() - cz) * ppb);
                    float yB = midY + (float) ((b.z0() + (row + 1) * b.step() - cz) * ppb);
                    patternLine(g, p, ex, yA, ex, yB, 1, 2, 3, RUBRIC_BORDER);
                }
                if (b.isBorderEdge(col, row, 0, 1)) {
                    float ey = midY + (float) ((b.z0() + (row + 1) * b.step() - cz) * ppb);
                    float xA = midX + (float) ((b.x0() + col * b.step() - cx) * ppb);
                    float xB = midX + (float) ((b.x0() + (col + 1) * b.step() - cx) * ppb);
                    patternLine(g, p, xA, ey, xB, ey, 1, 2, 3, RUBRIC_BORDER);
                }
            }
        }
    }

    /** Rivers drawn by width class 1..6, thickening downstream (after lines.js). */
    private static void drawStreams(GuiGraphics g, int[] p, FantasyOverlaySync.Answer a, float midX, float midY,
                                    double cx, double cz, float ppb) {
        int minW = FantasyPlate.minWidthForZoom(ppb);
        float zoomBoost = ppb >= 1f ? 1.35f : ppb >= 0.5f ? 1.1f : 0.85f;
        for (StreamLine s : a.streams()) {
            if (s.maxWidth() < minW) continue;
            int[] xzw = s.xzw();
            int m = s.points();
            for (int i = 1; i < m; i++) {
                int w0 = xzw[(i - 1) * 3 + 2], w1 = xzw[i * 3 + 2];
                int cls = Math.max(w0, w1);
                if (cls < minW) continue;
                int thick = Math.clamp(Math.round((0.55f + 0.42f * cls) * zoomBoost), 1, 4);
                float ax = midX + (float) ((xzw[(i - 1) * 3] - cx) * ppb);
                float ay = midY + (float) ((xzw[(i - 1) * 3 + 1] - cz) * ppb);
                float bx = midX + (float) ((xzw[i * 3] - cx) * ppb);
                float by = midY + (float) ((xzw[i * 3 + 1] - cz) * ppb);
                solidLine(g, p, ax, ay, bx, by, thick, RIVER);
            }
        }
    }

    /** Annal roads dashed (5px on, 4px off) and trails/sea lanes dotted (1px on, 3px off), after lines.js. */
    private static void drawRoads(GuiGraphics g, int[] p, FantasyOverlaySync.Answer a, float midX, float midY,
                                  double cx, double cz, float ppb) {
        for (RoadLine r : a.roads()) {
            int[] xz = r.xz();
            int m = r.points();
            int on = r.dotted() ? 1 : 5;
            int off = r.dotted() ? 3 : 4;
            for (int i = 1; i < m; i++) {
                float ax = midX + (float) ((xz[(i - 1) * 2] - cx) * ppb);
                float ay = midY + (float) ((xz[(i - 1) * 2 + 1] - cz) * ppb);
                float bx = midX + (float) ((xz[i * 2] - cx) * ppb);
                float by = midY + (float) ((xz[i * 2 + 1] - cz) * ppb);
                patternLine(g, p, ax, ay, bx, by, 1, on, off, ROAD);
            }
        }
    }

    /** Annal seats sized by population and fallen seats (delves), after marks.js. */
    @Nullable
    private static SeatMark drawSeats(GuiGraphics g, int[] p, FantasyOverlaySync.Answer a, float midX, float midY,
                                      double cx, double cz, float ppb, int mouseX, int mouseY) {
        SeatMark hovered = null;
        for (SeatMark s : a.seats()) {
            if (ppb < 0.125f && (s.kind() == SeatKind.HAMLET || s.kind() == SeatKind.TOWER)) continue;
            int x = Math.round(midX + (float) ((s.x() - cx) * ppb));
            int y = Math.round(midY + (float) ((s.z() - cz) * ppb));
            if (x < p[0] - 6 || x > p[2] + 6 || y < p[1] - 6 || y > p[3] + 6) continue;
            drawMark(g, s.kind(), x, y);
            if (!s.name().isEmpty() && Math.abs(mouseX - x) <= 6 && Math.abs(mouseY - y) <= 6) {
                hovered = s;
            }
        }
        return hovered;
    }

    private static void drawMark(GuiGraphics g, SeatKind kind, int x, int y) {
        switch (kind) {
            case CITY -> {
                // Star-crenellated double ring: ink tips, paper fill, bold ink core
                g.fill(x - 1, y - 5, x + 2, y + 6, INK);
                g.fill(x - 5, y - 1, x + 6, y + 2, INK);
                g.fill(x - 4, y - 4, x + 5, y + 5, INK);
                g.fill(x - 3, y - 3, x + 4, y + 4, PAPER);
                g.fill(x - 1, y - 1, x + 2, y + 2, INK);
            }
            case TOWN -> {
                g.fill(x - 3, y - 3, x + 4, y + 4, INK);
                g.fill(x - 2, y - 2, x + 3, y + 3, PAPER);
                g.fill(x - 1, y - 1, x + 2, y + 2, INK);
            }
            case VILLAGE -> {
                g.fill(x - 3, y - 3, x + 4, y + 4, PAPER);
                g.fill(x - 2, y - 2, x + 3, y + 3, INK);
            }
            case HAMLET -> {
                g.fill(x - 2, y - 2, x + 3, y + 3, INK);
                g.fill(x - 1, y - 1, x + 2, y + 2, PAPER);
            }
            case DELVE -> {
                // Broken arch over a ground bar in rubric red (marks.js delve)
                g.fill(x - 4, y + 2, x + 5, y + 3, RUBRIC);
                g.fill(x - 3, y - 2, x - 2, y + 2, RUBRIC);
                g.fill(x - 2, y - 3, x + 1, y - 2, RUBRIC);
                g.fill(x + 2, y - 1, x + 3, y + 2, RUBRIC);
                g.fill(x + 1, y - 2, x + 2, y - 1, RUBRIC);
            }
            case SHRINE -> {
                g.fill(x, y - 3, x + 1, y + 3, INK);
                g.fill(x - 2, y - 1, x + 3, y, INK);
            }
            case TOWER -> {
                g.fill(x - 2, y - 2, x + 3, y + 3, INK);
                g.fill(x - 1, y - 1, x + 2, y + 2, PAPER);
            }
        }
    }

    private static void solidLine(GuiGraphics g, int[] p, float ax, float ay, float bx, float by, int thick, int argb) {
        if (Math.max(ax, bx) < p[0] - thick || Math.min(ax, bx) > p[2] + thick
                || Math.max(ay, by) < p[1] - thick || Math.min(ay, by) > p[3] + thick) return;
        float dx = bx - ax, dy = by - ay;
        int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy))));
        int half = thick / 2;
        int hi = thick - half;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            int px = Math.round(ax + dx * t);
            int py = Math.round(ay + dy * t);
            if (px < p[0] - thick || px > p[2] + thick || py < p[1] - thick || py > p[3] + thick) continue;
            g.fill(px - half, py - half, px + hi, py + hi, argb);
        }
    }

    private static void patternLine(GuiGraphics g, int[] p, float ax, float ay, float bx, float by,
                                    int thick, int on, int off, int argb) {
        if (Math.max(ax, bx) < p[0] - thick || Math.min(ax, bx) > p[2] + thick
                || Math.max(ay, by) < p[1] - thick || Math.min(ay, by) > p[3] + thick) return;
        float dx = bx - ax, dy = by - ay;
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(dx, dy)));
        int period = Math.max(1, on + off);
        int half = thick / 2;
        int hi = thick - half;
        for (int i = 0; i <= steps; i++) {
            if (i % period >= on) continue;
            float t = (float) i / steps;
            int px = Math.round(ax + dx * t);
            int py = Math.round(ay + dy * t);
            if (px < p[0] - thick || px > p[2] + thick || py < p[1] - thick || py > p[3] + thick) continue;
            g.fill(px - half, py - half, px + hi, py + hi, argb);
        }
    }
}
