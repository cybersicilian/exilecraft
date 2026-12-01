package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import io.github.stainlessstasis.manifold.menu.GuiColors;
import io.github.stainlessstasis.satiscraftory.client.HudColors;
import io.github.stainlessstasis.satiscraftory.network.clientbound.ResourceScanResultPacket;
import io.github.stainlessstasis.satiscraftory.resource_scan.RichnessMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.FastColor;

import java.util.Arrays;

/**
 * The scanner's map filter (#1271): the last scan's ore counts drawn top-down, one square per chunk, north up, in the
 * top right corner while the scanner is held. Darker is leaner; amber is the scan's richest ground; faint grey is
 * ground the scan could not read (not loaded). A white dot is you. When Exile Wilderness's minimap is showing (an
 * atlas is carried), the same filter tints that map instead ({@link ScanMinimapTint}, #1329) and this one steps aside.
 */
final class ResourceScanMap {
    private static final int TARGET_SIZE = 66;
    private static final int MARGIN = 6;
    private static final int UNKNOWN_COLOR = 0x60404040;
    private static final int NONE_COLOR = 0xC0181818;

    private ResourceScanMap() {}

    static void render(GuiGraphics graphics, LocalPlayer player, int screenWidth) {
        ResourceScanResultPacket scan = ClientResourceScanState.getScan();
        int[] counts = ClientResourceScanState.getCounts();
        if (scan == null || counts.length == 0) return;
        int side = 2 * scan.radius() + 1;
        int cell = Math.max(2, TARGET_SIZE / side);
        int size = cell * side;
        int x0 = screenWidth - size - MARGIN;
        int y0 = MARGIN;
        int max = Arrays.stream(counts).max().orElse(0);
        graphics.fill(x0 - 1, y0 - 1, x0 + size + 1, y0 + size + 1, HudColors.BAR_TRACK_BG);
        for (int i = 0; i < counts.length; i++) {
            int cx = x0 + (i % side) * cell;
            int cy = y0 + (i / side) * cell;
            graphics.fill(cx, cy, cx + cell, cy + cell, color(RichnessMap.shade(counts[i], max)));
        }
        double px = player.getX() / 16.0 - (scan.originChunkX() - scan.radius());
        double pz = player.getZ() / 16.0 - (scan.originChunkZ() - scan.radius());
        if (px >= 0 && pz >= 0 && px < side && pz < side) {
            int dx = x0 + (int) (px * cell);
            int dz = y0 + (int) (pz * cell);
            graphics.fill(dx - 1, dz - 1, dx + 2, dz + 2, HudColors.PRIMARY_TEXT_COLOR);
        }
    }

    static int color(int shade) {
        if (shade == RichnessMap.UNKNOWN) return UNKNOWN_COLOR;
        if (shade == 0) return NONE_COLOR;
        float t = (float) shade / (RichnessMap.SHADES - 1);
        return FastColor.ARGB32.lerp(t, (GuiColors.ACCENT_COLOR_DARK & 0x00FFFFFF) | 0x80000000, GuiColors.ACCENT_COLOR);
    }
}
