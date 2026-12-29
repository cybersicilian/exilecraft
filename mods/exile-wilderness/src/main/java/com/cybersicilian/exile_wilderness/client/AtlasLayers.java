package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_core.map.MapLayers;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Other systems' layers on the atlas and its minimap (#2105): Exile Core's {@link MapLayers} (air, charted nests,
 * MineTorio's tags, panels and spidertron orders) and the IMC tints ({@link MinimapTints}, the scanner's richness).
 * Tints wash whole chunks, under the marks; a mark is its icon in a ring of its colour on the atlas, a dot on the
 * minimap, and is named on hover. A right-click on the open atlas goes to the layers as an order
 * ({@link MapLayers#order}, from {@link AtlasScreen}).
 */
final class AtlasLayers {
    /** Chunk washes stop below this many pixels a chunk: too many to fill and too small to read. */
    private static final float SMALLEST_CHUNK = 4;
    private static final int INK = 0xFF1A1008;
    private static final int PAPER = 0xFFE9DDBA;

    private AtlasLayers() {
    }

    /** The ground a square of {@code w} by {@code h} pixels shows, centred on ({@code cx, cz}). */
    static MapLayers.View view(ResourceKey<Level> dim, double cx, double cz, float w, float h, float perBlock, boolean full) {
        double hw = w / 2.0 / perBlock, hh = h / 2.0 / perBlock;
        return new MapLayers.View(dim, cx - hw, cz - hh, cx + hw, cz + hh, full);
    }

    /** Washes and marks on the open atlas's plate {@code p}; the mark under the mouse, for its name, or null. */
    @Nullable
    static MapLayers.Mark plate(GuiGraphics g, MapLayers.View view, int[] p, double cx, double cz, float perBlock, int mouseX, int mouseY) {
        int w = p[2] - p[0], h = p[3] - p[1], side = Math.max(w, h);
        if (perBlock * 16 >= SMALLEST_CHUNK) {
            washes(g, view, p[0], p[1], w, h, cx, cz, perBlock);
            MinimapTints.draw(g, (p[0] + p[2] - side) / 2, (p[1] + p[3] - side) / 2, side, cx, cz, perBlock);
        }
        MapLayers.Mark hovered = null;
        float midX = (p[0] + p[2]) / 2f, midY = (p[1] + p[3]) / 2f;
        for (MapLayers.Mark m : MapLayers.marks(view)) {
            float x = midX + (float) ((m.x() - cx) * perBlock), y = midY + (float) ((m.z() - cz) * perBlock);
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(x, y, 40);
            g.fill(-6, -6, 6, 6, m.argb());
            g.fill(-5, -5, 5, 5, PAPER);
            pose.scale(0.625f, 0.625f, 1);
            g.renderFakeItem(m.icon(), -8, -8);
            pose.popPose();
            if (Math.abs(mouseX - x) <= 6 && Math.abs(mouseY - y) <= 6) hovered = together(hovered, m);
        }
        return QuestInk.draw(g, view, p, cx, cz, perBlock, mouseX, mouseY, hovered);
    }

    /** Keep the names of overlapping marks in one tooltip, even when a court is also a realm seat. */
    static MapLayers.Mark together(@Nullable MapLayers.Mark previous, MapLayers.Mark next) {
        if (previous == null || previous.label().equals(next.label())) return next;
        Component label = previous.label().copy().append("\n").append(next.label());
        return new MapLayers.Mark(next.x(), next.z(), next.argb(), next.icon(), label);
    }

    /** Washes and marks on the minimap, a square of {@code size} pixels at ({@code x0, y0}) centred on ({@code px, pz}). */
    static void minimap(GuiGraphics g, MapLayers.View view, int x0, int y0, int size, double px, double pz, float perBlock) {
        washes(g, view, x0, y0, size, size, px, pz, perBlock);
        MinimapTints.draw(g, x0, y0, size, px, pz, perBlock);
        for (MapLayers.Mark m : MapLayers.marks(view)) {
            int mx = Math.round(x0 + size / 2f + (float) ((m.x() - px) * perBlock));
            int mz = Math.round(y0 + size / 2f + (float) ((m.z() - pz) * perBlock));
            g.fill(mx - 2, mz - 2, mx + 3, mz + 3, INK);
            g.fill(mx - 1, mz - 1, mx + 2, mz + 2, m.argb());
        }
    }

    private static void washes(GuiGraphics g, MapLayers.View view, int x0, int y0, int w, int h, double cx, double cz, float perBlock) {
        if (!MapLayers.any()) return;
        int cx0 = (int) Math.floor(view.x0() / 16), cx1 = (int) Math.floor(view.x1() / 16);
        int cz0 = (int) Math.floor(view.z0() / 16), cz1 = (int) Math.floor(view.z1() / 16);
        double midX = x0 + w / 2.0, midY = y0 + h / 2.0;
        for (int chz = cz0; chz <= cz1; chz++) {
            int top = (int) Math.round(midY + (chz * 16 - cz) * perBlock);
            int bottom = (int) Math.round(midY + (chz * 16 + 16 - cz) * perBlock);
            for (int chx = cx0; chx <= cx1; chx++) {
                int argb = MapLayers.tint(view, chx, chz);
                if ((argb >>> 24) == 0) continue;
                g.fill((int) Math.round(midX + (chx * 16 - cx) * perBlock), top, (int) Math.round(midX + (chx * 16 + 16 - cx) * perBlock), bottom, argb);
            }
        }
    }
}
