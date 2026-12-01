package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import io.github.stainlessstasis.satiscraftory.client.panel.PanelDraw;
import io.github.stainlessstasis.satiscraftory.network.clientbound.ResourceScanResultPacket;
import io.github.stainlessstasis.satiscraftory.resource_scan.RichnessMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

import java.util.Arrays;

/**
 * The scanner's map filter (#1271), drawn on the device's amber phosphor tube (ScannerDeviceScreen), never on the HUD
 * (docs/feedback.md): the last scan's ore counts top-down, one cell per chunk, north up, with the phosphor's dark grid
 * between cells. Brighter is richer; the darkest cells hold none; a lone dot marks a chunk that could not be read (not
 * loaded). The blinking dot is you, its tick the way you face, and a ring sweeps out from you as a scan comes in. No
 * words or numbers: the shape of the ground is the reading.
 */
final class ResourceScanMap {
    /** Phosphor: the glass between cells, an unread chunk's dot, then none up to the scan's richest. */
    private static final int GLASS = 0xFF140A03, UNREAD = 0xFF3A2208, NONE = 0xFF2A1808;
    private static final int[] SHADES = {NONE, 0xFF5A3208, 0xFF8A4E0C, 0xFFC87A14, 0xFFFFB030};
    private static final int GRID = 0xFF24150A, YOU = 0xFFFFE8B0, SWEEP = 0xFFFFC860;
    private static final long SWEEP_MS = 1400;

    private ResourceScanMap() {}

    /** The same richness palette also tints the atlas minimap. */
    static int color(int shade) {
        return SHADES[Math.max(0, Math.min(shade, SHADES.length - 1))];
    }

    /** Draws the last scan (or the bare grid before any) into the square tube at (x0, y0), {@code size} wide. */
    static void draw(GuiGraphics g, int x0, int y0, int size, LocalPlayer player, long nowMs) {
        ResourceScanResultPacket scan = ClientResourceScanState.getScan();
        int[] counts = ClientResourceScanState.getCounts();
        if (scan == null || counts.length == 0) {
            bareGrid(g, x0, y0, size);
            you(g, x0 + size / 2, y0 + size / 2, player, nowMs);
            return;
        }
        int side = 2 * scan.radius() + 1;
        int cell = Math.max(2, size / side);
        int span = cell * side;
        int mx = x0 + (size - span) / 2, my = y0 + (size - span) / 2;
        int gap = cell >= 3 ? 1 : 0;
        int max = Arrays.stream(counts).max().orElse(0);
        for (int i = 0; i < counts.length; i++) {
            int cx = mx + (i % side) * cell, cy = my + (i / side) * cell;
            int shade = RichnessMap.shade(counts[i], max);
            if (shade == RichnessMap.UNKNOWN) {
                g.fill(cx + cell / 2, cy + cell / 2, cx + cell / 2 + 1, cy + cell / 2 + 1, UNREAD);
            } else {
                g.fill(cx, cy, cx + cell - gap, cy + cell - gap, SHADES[Math.min(shade, SHADES.length - 1)]);
            }
        }
        float px = (float) (player.getX() / 16.0 - (scan.originChunkX() - scan.radius())) * cell;
        float pz = (float) (player.getZ() / 16.0 - (scan.originChunkZ() - scan.radius())) * cell;
        if (px >= 0 && pz >= 0 && px < span && pz < span) {
            int ux = mx + (int) px, uy = my + (int) pz;
            sweep(g, ux, uy, size, nowMs, x0, y0);
            you(g, ux, uy, player, nowMs);
        }
    }

    private static void bareGrid(GuiGraphics g, int x0, int y0, int size) {
        g.fill(x0, y0, x0 + size, y0 + size, GLASS);
        for (int k = 8; k < size; k += 8) {
            g.fill(x0 + k, y0, x0 + k + 1, y0 + size, GRID);
            g.fill(x0, y0 + k, x0 + size, y0 + k + 1, GRID);
        }
    }

    /** You: a blinking dot, and a short tick the way you face. */
    private static void you(GuiGraphics g, int x, int y, LocalPlayer player, long nowMs) {
        if ((nowMs / 400) % 3 == 2) return;
        double yaw = Math.toRadians(player.getYRot());
        PanelDraw.line(g, x, y, x - (float) Math.sin(yaw) * 4, y + (float) Math.cos(yaw) * 4, SWEEP);
        g.fill(x - 1, y - 1, x + 1, y + 1, YOU);
    }

    /** The ring a fresh scan sweeps out from you across the tube, clipped to it. */
    private static void sweep(GuiGraphics g, int x, int y, int size, long nowMs, int x0, int y0) {
        long elapsed = nowMs - ClientResourceScanState.getReceivedAtMillis();
        if (elapsed < 0 || elapsed > SWEEP_MS) return;
        float r = size * 0.8f * elapsed / SWEEP_MS;
        int dots = Math.max(12, (int) (r * 4));
        for (int k = 0; k < dots; k++) {
            double a = 2 * Math.PI * k / dots;
            int sx = x + (int) Math.round(r * Math.cos(a)), sy = y + (int) Math.round(r * Math.sin(a));
            if (sx >= x0 && sy >= y0 && sx < x0 + size && sy < y0 + size) g.fill(sx, sy, sx + 1, sy + 1, SWEEP);
        }
    }
}
