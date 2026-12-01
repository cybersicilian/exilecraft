package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.alchemy.CauldronView;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The cauldron drawn in section beside the scheme (#1219), as a vessel is drawn in an alchemical manuscript: steam above
 * the rim, the liquid line, sediment below. The marker sits at its depth on the vessel's axis; the nodes and curdles near
 * the marker's east-west section are drawn at theirs (curdles as dark knots, faint when keyed to a reagent this brew
 * lacks). Higher on the sheet is higher in the pot. No numbers: the depth is read off the vessel, like the map's plan.
 */
final class SchemeCutaway {
    /** The panel's width, left of the sheet, in the sheet's pixels. */
    static final int WIDTH = 38;
    private static final int GAP = 3;
    /** Map units either side of the marker that the section shows, east to west, and how near it a node must lie. */
    private static final float SPAN = 6, PLANE = 3;
    private static final int STEAM = 0x603B2414;

    private SchemeCutaway() {}

    static void draw(GuiGraphics g, CauldronView v, int y0, long t) {
        int size = SchemeOverlay.SIZE;
        int x = -WIDTH - GAP;
        g.blit(SchemeOverlay.PAPER, x, y0, 0f, 0f, WIDTH, size, size, size);
        float mid = x + WIDTH / 2f, surface = y0 + size / 2f;
        float hw = WIDTH / 2f - 6, bottom = y0 + size - 6, bowl = bottom - hw;
        float zScale = (size / 2f - 12) / v.depth(), hScale = hw / SPAN;

        vessel(g, mid, hw, surface, bowl);
        sediment(g, mid, hw, surface, bowl, bottom);
        steam(g, mid, hw, y0 + 6, surface - 8, t);
        SchemeOverlay.line(g, mid - hw, surface, mid + hw, surface, SchemeOverlay.INK, 1);

        if (!v.sludge()) {
            int[] c = v.curdles();
            for (int i = 0; i + CauldronView.CURDLE - 1 < c.length; i += CauldronView.CURDLE) {
                float r = c[i + 3] / 100f;
                if (Math.abs(c[i + 1] / 100f - v.markerY()) > r + PLANE) continue;
                float dx = (c[i] / 100f - v.markerX()) * hScale;
                if (Math.abs(dx) > hw + r * hScale) continue;
                if (c[i + 4] == 0) RenderSystem.setShaderColor(1, 1, 1, 0.35f);
                SchemeOverlay.blitCentred(g, SchemeOverlay.BLOT, mid + dx, depthY(surface, c[i + 2] / 100f, zScale, y0, size),
                        Math.max(5, Math.round(r * 2 * Math.min(hScale, zScale))));
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
            int[] n = v.nodes();
            String[] ids = v.nodeIds();
            for (int i = 0, k = 0; i + CauldronView.NODE - 1 < n.length; i += CauldronView.NODE, k++) {
                if (k >= ids.length || ids[k].isEmpty()) continue;   // a node still in fog has no depth to show
                if (Math.abs(n[i + 1] / 100f - v.markerY()) > PLANE) continue;
                float dx = (n[i] / 100f - v.markerX()) * hScale;
                if (Math.abs(dx) > hw) continue;
                SchemeOverlay.blitCentred(g, SchemeOverlay.iconFor(ids[k], n[i + 4]), mid + dx,
                        depthY(surface, n[i + 2] / 100f, zScale, y0, size), 7);
            }
        }
        float my = depthY(surface, v.markerZ(), zScale, y0, size);
        float glow = v.markerZ() < 0 ? 1 - 0.6f * Math.min(1, -v.markerZ() / v.depth()) : 1;   // dimmer the deeper it settles
        RenderSystem.setShaderColor(1, 1, 1, glow);
        SchemeOverlay.blitCentred(g, SchemeOverlay.marker(v.base()), mid, my, 9);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static float depthY(float surface, float z, float zScale, int y0, int size) {
        return Mth.clamp(surface - z * zScale, y0 + 4, y0 + size - 4);
    }

    /** The pot in section: straight walls from a lipped rim, rounding into the bowl. */
    private static void vessel(GuiGraphics g, float mid, float hw, float surface, float bowl) {
        int ink = SchemeOverlay.INK;
        float rim = surface - 6;
        SchemeOverlay.line(g, mid - hw - 3, rim, mid - hw, rim, ink, 1);
        SchemeOverlay.line(g, mid + hw, rim, mid + hw + 3, rim, ink, 1);
        SchemeOverlay.line(g, mid - hw, rim, mid - hw, bowl, ink, 1);
        SchemeOverlay.line(g, mid + hw, rim, mid + hw, bowl, ink, 1);
        int steps = Math.max(12, Math.round(hw * 3));
        for (int i = 0; i <= steps; i++) {
            double a = Math.PI * i / steps;
            SchemeOverlay.dot(g, mid - (float) Math.cos(a) * hw, bowl + (float) Math.sin(a) * hw, ink);
        }
    }

    /** Stippled sediment, thicker toward the bottom of the bowl. */
    private static void sediment(GuiGraphics g, float mid, float hw, float surface, float bowl, float bottom) {
        for (int y = Math.round(surface) + 3; y < bottom - 1; y += 2) {
            float share = (y - surface) / (bottom - surface);
            float half = y <= bowl ? hw : (float) Math.sqrt(Math.max(0, hw * hw - (y - bowl) * (y - bowl)));
            for (int x = Math.round(mid - half) + 1; x < mid + half - 1; x += 2) {
                int hash = (x * 73856093 ^ y * 19349663) & 0xFF;
                if (hash < share * share * 200) SchemeOverlay.dot(g, x, y, SchemeOverlay.INK_FAINT);
            }
        }
    }

    /** Wisps of steam rising from the rim, drifting with time. */
    private static void steam(GuiGraphics g, float mid, float hw, float top, float from, long t) {
        for (int w = 0; w < 3; w++) {
            for (float y = from; y > top; y -= 2) {
                float x = mid + (w - 1) * hw * 0.5f + Mth.sin(y * 0.18f + t * 0.08f + w * 2.1f) * 2.5f;
                if (((int) y / 2 + w) % 3 != 0) SchemeOverlay.dot(g, x, y, STEAM);
            }
        }
    }
}
